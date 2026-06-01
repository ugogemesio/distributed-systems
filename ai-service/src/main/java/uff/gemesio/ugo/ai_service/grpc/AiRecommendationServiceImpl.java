package uff.gemesio.ugo.ai_service.grpc;

import java.time.Instant;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;

import io.grpc.stub.StreamObserver;
import uff.gemesio.ugo.ai_service.grpc.AiRecommendationProto.CheckinRecommendationRequest;
import uff.gemesio.ugo.ai_service.grpc.AiRecommendationProto.RecommendationResponse;
import uff.gemesio.ugo.ai_service.grpc.AiRecommendationServiceGrpc.AiRecommendationServiceImplBase;

@Component
public class AiRecommendationServiceImpl extends AiRecommendationServiceImplBase {

    private final RecommendationService recommendationService;

    public AiRecommendationServiceImpl(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @Override
    public void getRecommendation(CheckinRecommendationRequest request, StreamObserver<RecommendationResponse> responseObserver) {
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
