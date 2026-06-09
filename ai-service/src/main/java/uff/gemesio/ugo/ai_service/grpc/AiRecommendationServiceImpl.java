package uff.gemesio.ugo.ai_service.grpc;

import java.time.Instant;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;

import io.grpc.stub.StreamObserver;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import uff.gemesio.ugo.ai_service.grpc.AiRecommendationProto.CheckinRecommendationRequest;
import uff.gemesio.ugo.ai_service.grpc.AiRecommendationProto.RecommendationResponse;
import uff.gemesio.ugo.ai_service.grpc.AiRecommendationServiceGrpc.AiRecommendationServiceImplBase;

@Component
public class AiRecommendationServiceImpl extends AiRecommendationServiceImplBase {

    private final RecommendationService recommendationService;
    private final Counter grpcCallsCounter;

    public AiRecommendationServiceImpl(RecommendationService recommendationService, MeterRegistry meterRegistry) {
        this.recommendationService = recommendationService;
        this.grpcCallsCounter = Counter.builder("grpc_server_calls_total")
                .description("Total gRPC calls received by ai-service")
                .tag("method", "getRecommendation")
                .register(meterRegistry);
    }

    @Override
    public void getRecommendation(CheckinRecommendationRequest request, StreamObserver<RecommendationResponse> responseObserver) {
        grpcCallsCounter.increment();
        Instant checkinInstant = Instant.parse(request.getCheckinTime());
        String recommendation = recommendationService.generateRecommendation(request.getUserId(), request.getLocation(), checkinInstant);

        RecommendationResponse response = RecommendationResponse.newBuilder()
                .setUserId(request.getUserId())
                .setLocation(request.getLocation())
                .setRecommendation(recommendation)
                .setGeneratedAt(DateTimeFormatter.ISO_INSTANT.format(Instant.now()))
                .setSource("rule-based")
                .build();
        System.out.println(response);
        System.out.println(request);
        System.out.println(responseObserver);

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }
}
