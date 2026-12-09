package academy.tochkavhoda.competition.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record ApplicationDtoResponse(String id, String ownerLogin, String title, String description, List<String> directions, BigDecimal amount) {}
