package com.example.settlement.actor;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.SupervisorStrategy;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.cluster.sharding.typed.javadsl.EntityTypeKey;
import org.apache.pekko.persistence.typed.PersistenceId;
import org.apache.pekko.persistence.typed.javadsl.*;
import com.example.settlement.actor.SettlementContextCommand.*;
import com.example.settlement.actor.SettlementContextEvent.*;
import com.example.settlement.domain.SettlementContext;
import com.example.settlement.service.FundTransferService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;

public class SettlementContextActor extends EventSourcedBehavior<SettlementContextCommand, SettlementContextEvent, SettlementContextState> {
    
    private static final Logger log = LoggerFactory.getLogger(SettlementContextActor.class);
    
    public static final EntityTypeKey<SettlementContextCommand> ENTITY_TYPE_KEY =
            EntityTypeKey.create(SettlementContextCommand.class, "SettlementContext");
    
    private final String contextId;
    private final ActorContext<SettlementContextCommand> context;
    private final FundTransferService fundTransferService;
    
    private SettlementContextActor(
            ActorContext<SettlementContextCommand> context,
            PersistenceId persistenceId,
            String contextId,
            FundTransferService fundTransferService) {
        super(persistenceId);
        this.context = context;
        this.contextId = contextId;
        this.fundTransferService = fundTransferService;
    }
    
    public static Behavior<SettlementContextCommand> create(String contextId, FundTransferService fundTransferService) {
        return Behaviors.setup(ctx ->
                Behaviors.supervise(
                        new SettlementContextActor(
                                ctx,
                                PersistenceId.of(ENTITY_TYPE_KEY.name(), contextId),
                                contextId,
                                fundTransferService
                        )
                ).onFailure(SupervisorStrategy.restartWithBackoff(Duration.ofMillis(200), Duration.ofSeconds(5), 0.1))
        );
    }
    
    @Override
    public SettlementContextState emptyState() {
        return SettlementContextState.empty();
    }
    
    @Override
    public CommandHandler<SettlementContextCommand, SettlementContextEvent, SettlementContextState> commandHandler() {
        return newCommandHandlerBuilder()
                .forAnyState()
                .onCommand(AddItem.class, this::onAddItem)
                .onCommand(GetState.class, this::onGetState)
                .onCommand(TriggerSettlement.class, this::onTriggerSettlement)
                .onCommand(SettlementCompleted.class, this::onSettlementCompleted)
                .build();
    }
    
    private Effect<SettlementContextEvent, SettlementContextState> onAddItem(
            SettlementContextState state, AddItem command) {
        
        String bucketId = command.getBucketId();
        log.info("Processing AddItem for entity: {}, bucketId: {}, item: {}", 
                contextId, bucketId, command.getItem().getId());
        
        // If this is a new context OR the current context is settled with a different bucketId,
        // create a new context with the incoming bucketId
        if (state.isEmpty() || (state.isSettled() && !bucketId.equals(state.getContextId()))) {
            Instant now = Instant.now();
            log.info("Creating new context with bucketId: {} (previous state: {})", 
                    bucketId, state.isEmpty() ? "empty" : "settled");
            return Effect()
                    .persist(new ContextCreated(bucketId, now))
                    .thenRun(newState -> {
                        // After creation, process the add item
                        context.getSelf().tell(command);
                    });
        }
        
        // Check if bucket is already full or settled (same bucketId)
        if (state.isSettled()) {
            command.getReplyTo().tell(new AddItemResponse(
                    false, state.getContextId(), "Context is already settled", state.toSettlementContext()));
            return Effect().none();
        }
        
        if (state.isFull()) {
            command.getReplyTo().tell(new AddItemResponse(
                    false, state.getContextId(), "Context bucket is full", state.toSettlementContext()));
            return Effect().none();
        }
        
        Instant now = Instant.now();
        int newCount = state.getItems().size() + 1;
        
        // Check if this item will make bucket full
        boolean willBeFull = newCount >= SettlementContextState.MAX_BUCKET_SIZE;
        
        if (willBeFull) {
            return Effect()
                    .persist(Arrays.asList(
                            new ItemAdded(command.getItem(), now, newCount),
                            new StateChangedToForSettlement(now)
                    ))
                    .thenRun(newState -> {
                        log.info("Bucket {} reached max items, state changed to FOR_SETTLEMENT", newState.getContextId());
                        command.getReplyTo().tell(new AddItemResponse(
                                true, newState.getContextId(), "Item added, bucket ready for settlement", newState.toSettlementContext()));
                        
                        // Auto-trigger settlement
                        triggerSettlementAsync(newState);
                    });
        } else {
            return Effect()
                    .persist(new ItemAdded(command.getItem(), now, newCount))
                    .thenRun(newState -> {
                        log.info("Item added to bucket {}, current count: {}", newState.getContextId(), newCount);
                        command.getReplyTo().tell(new AddItemResponse(
                                true, newState.getContextId(), "Item added successfully", newState.toSettlementContext()));
                    });
        }
    }
    
    private Effect<SettlementContextEvent, SettlementContextState> onGetState(
            SettlementContextState state, GetState command) {
        
        if (state.isEmpty()) {
            command.getReplyTo().tell(new GetStateResponse(null));
        } else {
            command.getReplyTo().tell(new GetStateResponse(state.toSettlementContext()));
        }
        return Effect().none();
    }
    
    private Effect<SettlementContextEvent, SettlementContextState> onTriggerSettlement(
            SettlementContextState state, TriggerSettlement command) {
        
        log.info("Triggering settlement for bucket: {}", state.getContextId());
        
        if (state.isEmpty()) {
            command.getReplyTo().tell(new SettlementResponse(false, null, "Context does not exist"));
            return Effect().none();
        }
        
        if (state.isSettled()) {
            command.getReplyTo().tell(new SettlementResponse(
                    true, state.getSettledTransactionId(), "Already settled"));
            return Effect().none();
        }
        
        if (!state.isReadyForSettlement()) {
            command.getReplyTo().tell(new SettlementResponse(
                    false, null, "Context is not ready for settlement"));
            return Effect().none();
        }
        
        // Perform settlement asynchronously
        triggerSettlementWithReply(state, command.getReplyTo());
        
        return Effect().none();
    }
    
    private void triggerSettlementAsync(SettlementContextState state) {
        context.pipeToSelf(
                fundTransferService.transferFunds(state.toSettlementContext()),
                (result, throwable) -> {
                    if (throwable != null) {
                        return new SettlementCompleted(null, false, throwable.getMessage());
                    }
                    return new SettlementCompleted(result.getTransactionId(), result.isSuccess(), result.getMessage());
                }
        );
    }
    
    private void triggerSettlementWithReply(SettlementContextState state, ActorRef<SettlementResponse> replyTo) {
        context.pipeToSelf(
                fundTransferService.transferFunds(state.toSettlementContext()),
                (result, throwable) -> {
                    if (throwable != null) {
                        replyTo.tell(new SettlementResponse(false, null, throwable.getMessage()));
                        return new SettlementCompleted(null, false, throwable.getMessage());
                    }
                    replyTo.tell(new SettlementResponse(result.isSuccess(), result.getTransactionId(), result.getMessage()));
                    return new SettlementCompleted(result.getTransactionId(), result.isSuccess(), result.getMessage());
                }
        );
    }
    
    private Effect<SettlementContextEvent, SettlementContextState> onSettlementCompleted(
            SettlementContextState state, SettlementCompleted command) {
        
        Instant now = Instant.now();
        
        if (command.isSuccess()) {
            log.info("Settlement completed successfully for context: {}, transactionId: {}",
                    contextId, command.getTransactionId());
            return Effect()
                    .persist(new SettlementSucceeded(command.getTransactionId(), now))
                    .thenRun(newState -> log.info("Context {} marked as SETTLED", contextId));
        } else {
            log.error("Settlement failed for context: {}, error: {}", contextId, command.getErrorMessage());
            return Effect()
                    .persist(new SettlementFailed(command.getErrorMessage(), now))
                    .thenRun(newState -> log.warn("Settlement failed for context {}", contextId));
        }
    }
    
    @Override
    public EventHandler<SettlementContextState, SettlementContextEvent> eventHandler() {
        return newEventHandlerBuilder()
                .forAnyState()
                .onEvent(ContextCreated.class, (state, event) ->
                        SettlementContextState.create(event.getContextId(), event.getCreatedAt()))
                .onEvent(ItemAdded.class, (state, event) ->
                        state.addItem(event.getItem(), event.getAddedAt()))
                .onEvent(StateChangedToForSettlement.class, (state, event) ->
                        state.transitionToForSettlement(event.getChangedAt()))
                .onEvent(SettlementSucceeded.class, (state, event) ->
                        state.markSettled(event.getTransactionId(), event.getSettledAt()))
                .onEvent(SettlementFailed.class, (state, event) ->
                        state.markFailed(event.getErrorMessage(), event.getFailedAt()))
                .build();
    }
    
    @Override
    public RetentionCriteria retentionCriteria() {
        return RetentionCriteria.snapshotEvery(10, 2);
    }
}
