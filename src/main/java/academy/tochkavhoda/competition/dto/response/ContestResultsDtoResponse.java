package academy.tochkavhoda.competition.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record ContestResultsDtoResponse(List<WinnerDtoResponse> winners, BigDecimal remainingBudget) {}
