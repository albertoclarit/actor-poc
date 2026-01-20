package com.example.settlement.config;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.ActorSystem;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.cluster.sharding.typed.javadsl.ClusterSharding;
import org.apache.pekko.management.javadsl.PekkoManagement;
import org.apache.pekko.management.cluster.bootstrap.ClusterBootstrap;
import com.example.settlement.actor.SettlementBucketManager;
import com.example.settlement.service.FundTransferService;
import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class AkkaConfig {
    
    private static final Logger log = LoggerFactory.getLogger(AkkaConfig.class);
    
    @Value("${pekko.remote.artery.canonical.hostname:127.0.0.1}")
    private String hostname;
    
    @Value("${pekko.remote.artery.canonical.port:2551}")
    private int port;
    
    private ActorSystem<Void> actorSystem;
    
    @Bean
    public Config akkaTypesafeConfig() {
        Config baseConfig = ConfigFactory.load("application.conf");
        
        // Override with environment-specific settings
        String overrides = String.format(
                "pekko.remote.artery.canonical.hostname = \"%s\"\n" +
                "pekko.remote.artery.canonical.port = %d",
                hostname, port
        );
        
        return ConfigFactory.parseString(overrides).withFallback(baseConfig);
    }
    
    @Bean
    public ActorSystem<Void> actorSystem(Config akkaTypesafeConfig) {
        actorSystem = ActorSystem.create(Behaviors.empty(), "settlement-system", akkaTypesafeConfig);
        log.info("Pekko ActorSystem created: {}", actorSystem.name());
        
        // Start Pekko Management and Cluster Bootstrap for K8s discovery
        PekkoManagement.get(actorSystem).start();
        ClusterBootstrap.get(actorSystem).start();
        log.info("Pekko Management and Cluster Bootstrap started");
        
        return actorSystem;
    }
    
    @Bean
    public ClusterSharding clusterSharding(ActorSystem<Void> actorSystem) {
        return ClusterSharding.get(actorSystem);
    }
    
    @Bean
    public ActorRef<SettlementBucketManager.Command> settlementBucketManager(
            ActorSystem<Void> actorSystem,
            ClusterSharding clusterSharding,
            FundTransferService fundTransferService) {
        
        return actorSystem.systemActorOf(
                SettlementBucketManager.create(clusterSharding, fundTransferService),
                "settlement-bucket-manager",
                org.apache.pekko.actor.typed.Props.empty()
        );
    }
    
    @PreDestroy
    public void shutdown() {
        if (actorSystem != null) {
            log.info("Shutting down Pekko ActorSystem...");
            actorSystem.terminate();
            try {
                actorSystem.getWhenTerminated().toCompletableFuture().get(Duration.ofSeconds(10).toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (Exception e) {
                log.warn("Error during ActorSystem shutdown", e);
            }
        }
    }
}
