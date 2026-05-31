package uff.gemesio.ugo.ai_service.grpc;

import jakarta.annotation.PreDestroy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;

@Component
public class GrpcServerRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(GrpcServerRunner.class);

    private final AiRecommendationServiceImpl aiRecommendationService;
    private final int port;
    private Server server;

    public GrpcServerRunner(AiRecommendationServiceImpl aiRecommendationService,
                            @Value("${grpc.server.port:9091}") int port) {
        this.aiRecommendationService = aiRecommendationService;
        this.port = port;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        this.server = NettyServerBuilder.forPort(port)
                .addService(aiRecommendationService)
                .build()
                .start();

        log.info("gRPC server started on port {}", port);
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop));
    }

    @PreDestroy
    public void stop() {
        if (server != null && !server.isShutdown()) {
            server.shutdown();
            log.info("gRPC server stopped");
        }
    }
}
