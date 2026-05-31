package uff.gemesio.ugo.ai_service.grpc;

import java.time.Instant;
import java.time.ZoneId;

import org.springframework.stereotype.Component;

@Component
public class RecommendationService {

    public String generateRecommendation(String userId, String location, Instant checkinTime) {
        if (location != null && location.toLowerCase().contains("yoga")) {
            return "Experimente uma sessão de alongamento e respire profundamente.";
        }

        int hour = checkinTime.atZone(ZoneId.systemDefault()).getHour();
        if (hour < 10) {
            return "Bom dia! Comece com mobilidade e um aquecimento leve.";
        }
        if (hour >= 18) {
            return "Boa noite! Foque em exercícios de força moderada e recuperação.";
        }

        if (location != null && location.toLowerCase().contains("musculação")) {
            return "Considere fortalecer a técnica e usar cargas confortáveis.";
        }

        int strategy = Math.abs(userId != null ? userId.hashCode() : 0) % 3;
        return switch (strategy) {
            case 0 -> "Tente um circuito rápido com foco em postura e respiração.";
            case 1 -> "Inclua exercícios de core para estabilidade durante o check-in.";
            default -> "Finalize com alongamento para melhorar sua recuperação.";
        };
    }
}
