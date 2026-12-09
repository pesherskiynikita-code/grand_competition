package academy.tochkavhoda.competition.dto.request;

import java.math.BigDecimal;
import java.util.List;

public record ApplicationDtoRequest(String title, String description, List<String> directions, BigDecimal amount) {}
