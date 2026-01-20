package com.example.settlement.actor;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;
import org.apache.pekko.cluster.sharding.typed.javadsl.ClusterSharding;
import org.apache.pekko.cluster.sharding.typed.javadsl.Entity;
import org.apache.pekko.cluster.sharding.typed.javadsl.EntityRef;
import com.example.settlement.domain.SettlementItem;
import com.example.settlement.service.FundTransferService;
import com.github.f4b6a3.uuid.UuidCreator;
import lombok.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class SettlementBucketManager extends AbstractBehavior<SettlementBucketManager.Command> {
    
    private static final Logger log = LoggerFactory.getLogger(SettlementBucketManager.class);
    
    public sealed interface Command {}
    
    @Value
    public static final class AddSettlementItem implements Command {
        SettlementItem item;
        ActorRef<SettlementContextCommand.AddItemResponse> replyTo;
    }
    
    @Value
    public static final class GetContext implements Command {
        String contextId;
        ActorRef<SettlementContextCommand.GetStateResponse> replyTo;
    }
    
    @Value
    public static final class TriggerSettlement implements Command {
        String contextId;
        ActorRef<SettlementContextCommand.SettlementResponse> replyTo;
    }
    
    @Value
    public static final class GetCurrentBucketId implements Command {
        ActorRef<CurrentBucketIdResponse> replyTo;
    }
    
    @Value
    public static final class CurrentBucketIdResponse {
        String bucketId;
    }
    
    @Value
    public static final class CreateNewBucket implements Command {
        ActorRef<CurrentBucketIdResponse> replyTo;
    }
    
    private final ClusterSharding sharding;
    private final FundTransferService fundTransferService;
    private final ConcurrentMap<Integer, String> midToBucketIdMap;
    
    private SettlementBucketManager(
            ActorContext<Command> context,
            ClusterSharding sharding,
            FundTransferService fundTransferService) {
        super(context);
        this.sharding = sharding;
        this.fundTransferService = fundTransferService;
        this.midToBucketIdMap = new ConcurrentHashMap<>();
        
        initializeClusterSharding();
        
        log.info("SettlementBucketManager started - using settlementMid for routing, unique bucketId for identification");
    }
    
    public static Behavior<Command> create(ClusterSharding sharding, FundTransferService fundTransferService) {
        return Behaviors.setup(context -> new SettlementBucketManager(context, sharding, fundTransferService));
    }
    
    private void initializeClusterSharding() {
        sharding.init(
                Entity.of(SettlementContextActor.ENTITY_TYPE_KEY, entityContext ->
                        SettlementContextActor.create(entityContext.getEntityId(), fundTransferService)
                ).withStopMessage(null)
        );
    }
    
    @Override
    public Receive<Command> createReceive() {
        return newReceiveBuilder()
                .onMessage(AddSettlementItem.class, this::onAddSettlementItem)
                .onMessage(GetContext.class, this::onGetContext)
                .onMessage(TriggerSettlement.class, this::onTriggerSettlement)
                .onMessage(GetCurrentBucketId.class, this::onGetCurrentBucketId)
                .onMessage(CreateNewBucket.class, this::onCreateNewBucket)
                .build();
    }
    
    private Behavior<Command> onAddSettlementItem(AddSettlementItem command) {
        Integer mid = command.getItem().getSettlementMid();
        // Use settlementMid as entity ID for consistent routing
        String entityId = String.valueOf(mid);
        
        // Get or create a unique bucket ID for this MID
        String bucketId = midToBucketIdMap.computeIfAbsent(mid, 
                k -> UuidCreator.getTimeOrderedEpoch().toString());
        
        log.info("Adding settlement item: {} to entity: {}, bucketId: {}", 
                command.getItem().getId(), entityId, bucketId);
        
        EntityRef<SettlementContextCommand> entityRef = sharding.entityRefFor(
                SettlementContextActor.ENTITY_TYPE_KEY, entityId);
        
        entityRef.<SettlementContextCommand.AddItemResponse>ask(
                replyTo -> new SettlementContextCommand.AddItem(command.getItem(), bucketId, replyTo),
                Duration.ofSeconds(10)
        ).whenComplete((response, throwable) -> {
            if (throwable != null) {
                log.error("Failed to add item to entity: {}", entityId, throwable);
                command.getReplyTo().tell(new SettlementContextCommand.AddItemResponse(
                        false, entityId, "Failed: " + throwable.getMessage(), null));
            } else {
                command.getReplyTo().tell(response);
                
                // If bucket is full/settled, remove from map so next item gets new bucket
                if (response.getContext() != null && 
                    (response.getContext().isReadyForSettlement() || response.getContext().getState().equals("SETTLED"))) {
                    midToBucketIdMap.remove(mid);
                    log.info("Bucket {} for MID {} is full/settled, will create new bucket for next item", 
                            bucketId, mid);
                }
            }
        });
        
        return this;
    }
    
    private Behavior<Command> onGetContext(GetContext command) {
        EntityRef<SettlementContextCommand> entityRef = sharding.entityRefFor(
                SettlementContextActor.ENTITY_TYPE_KEY, command.getContextId());
        
        entityRef.<SettlementContextCommand.GetStateResponse>ask(
                SettlementContextCommand.GetState::new,
                Duration.ofSeconds(10)
        ).whenComplete((response, throwable) -> {
            if (throwable != null) {
                log.error("Failed to get context: {}", command.getContextId(), throwable);
                command.getReplyTo().tell(new SettlementContextCommand.GetStateResponse(null));
            } else {
                command.getReplyTo().tell(response);
            }
        });
        
        return this;
    }
    
    private Behavior<Command> onTriggerSettlement(TriggerSettlement command) {
        EntityRef<SettlementContextCommand> entityRef = sharding.entityRefFor(
                SettlementContextActor.ENTITY_TYPE_KEY, command.getContextId());
        
        entityRef.<SettlementContextCommand.SettlementResponse>ask(
                SettlementContextCommand.TriggerSettlement::new,
                Duration.ofSeconds(30)
        ).whenComplete((response, throwable) -> {
            if (throwable != null) {
                log.error("Failed to trigger settlement for context: {}", command.getContextId(), throwable);
                command.getReplyTo().tell(new SettlementContextCommand.SettlementResponse(
                        false, null, "Failed: " + throwable.getMessage()));
            } else {
                command.getReplyTo().tell(response);
            }
        });
        
        return this;
    }
    
    private Behavior<Command> onGetCurrentBucketId(GetCurrentBucketId command) {
        // No longer using random bucket IDs - return info message
        command.getReplyTo().tell(new CurrentBucketIdResponse("Using settlementMid as entity ID"));
        return this;
    }
    
    private Behavior<Command> onCreateNewBucket(CreateNewBucket command) {
        // No longer needed - settlementMid determines the entity
        command.getReplyTo().tell(new CurrentBucketIdResponse("Using settlementMid as entity ID"));
        return this;
    }
}
