package academy.tochkavhoda.competition.model;

import java.math.BigDecimal;
import java.util.List;

public record GrantApplication(String id, String ownerLogin, String title, String description,
                               List<String> directions, BigDecimal amount) {
    public GrantApplication {
        directions = List.copyOf(directions);
    }
}
