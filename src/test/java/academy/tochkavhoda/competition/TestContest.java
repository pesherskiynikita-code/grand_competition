package academy.tochkavhoda.competition;

import academy.tochkavhoda.competition.dto.request.ApplicationDtoRequest;
import academy.tochkavhoda.competition.dto.request.ApplicationsDtoRequest;
import academy.tochkavhoda.competition.dto.request.DirectionsDtoRequest;
import academy.tochkavhoda.competition.dto.request.FinishDtoRequest;
import academy.tochkavhoda.competition.dto.request.RatingDtoRequest;
import academy.tochkavhoda.competition.dto.response.ApplicationDtoResponse;
import academy.tochkavhoda.competition.dto.response.ApplicationsDtoResponse;
import academy.tochkavhoda.competition.dto.response.ContestResultsDtoResponse;
import academy.tochkavhoda.competition.dto.response.RatedApplicationsDtoResponse;
import academy.tochkavhoda.competition.server.Server;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestContest extends TestBase {
    private static final String PASSWORD = "secret123";

    private String owner;
    private String expert;

    @BeforeEach
    void registerUsers() {
        assertSuccess(registerParticipant("owner", PASSWORD));
        assertSuccess(registerExpert("expert", PASSWORD));
        owner = loginAndGetToken("owner", PASSWORD);
        expert = loginAndGetToken("expert", PASSWORD);
    }

    @Test
    void invalidBatchDoesNotSaveAnyApplication() {
        assertError(server.addApplications(owner, batch(application("Первая", "IT", 100),
                application("Вторая", "IT", 0))), "Запрашиваемая сумма должна быть положительной");
        assertTrue(byDirections("IT").isEmpty());
        assertError(server.addApplications(owner, batch()), "Список заявок не может быть пустым");
        assertError(server.addApplications(owner, "{"), "Некорректный JSON-запрос");
        assertError(server.addApplications(expert, batch(application("Первая", "IT", 100))),
                "Операция недоступна для этой роли");
        assertError(server.addApplications(null, batch(application("Первая", "IT", 100))), "Недействительный токен");
    }

    @Test
    void expertCanFilterAndChangeOnlyOwnRating() {
        String it = add("Сайт", "IT", 100);
        String ecology = add("Лес", "Экология", 100);
        String music = add("Оркестр", "Музыка", 100);
        assertEquals(List.of(it, ecology), byDirections("IT", "Экология").stream()
                .map(ApplicationDtoResponse::id).toList());
        assertEquals(List.of(it), byDirections("IT").stream().map(ApplicationDtoResponse::id).toList());
        assertError(server.getApplicationsByDirections(expert, gson.toJson(new DirectionsDtoRequest(List.of("Музыка")))),
                "Направления должны входить в список направлений эксперта");
        assertError(server.rateApplication(expert, rating(music, 5)), "У заявки нет общих направлений с экспертом");
        assertError(server.rateApplication(expert, rating(it, 6)), "Оценка должна быть целым числом от 1 до 5");
        assertError(server.rateApplication(owner, rating(it, 3)), "Операция недоступна для этой роли");
        assertError(server.rateApplication(expert, rating("unknown", 3)), "Заявка не найдена");

        assertSuccess(registerExpert("expert2", PASSWORD));
        String secondExpert = loginAndGetToken("expert2", PASSWORD);
        assertEmptySuccess(server.rateApplication(expert, rating(it, 2)));
        assertEmptySuccess(server.rateApplication(secondExpert, rating(it, 4)));
        assertEmptySuccess(server.rateApplication(expert, rating(it, 5)));
        assertEquals(5, rated(expert).applications().get(0).score());
        assertEquals(4, rated(secondExpert).applications().get(0).score());
        assertEmptySuccess(server.removeRating(expert, it));
        assertTrue(rated(expert).applications().isEmpty());
        assertEquals(4, rated(secondExpert).applications().get(0).score());
        assertError(server.removeRating(expert, it), "Оценка не найдена");
    }

    @Test
    void cancellationAndParticipantDepartureRemoveApplicationsAndRatings() {
        assertSuccess(registerParticipant("other", PASSWORD));
        String other = loginAndGetToken("other", PASSWORD);
        String cancelled = add("Отменяемая", "IT", 100);
        String removed = add("Удаляемая", "IT", 100);
        assertEmptySuccess(server.rateApplication(expert, rating(cancelled, 5)));
        assertEmptySuccess(server.rateApplication(expert, rating(removed, 5)));

        assertError(server.cancelApplication(other, cancelled), "Отменить заявку может только её автор");
        assertEmptySuccess(server.cancelApplication(owner, cancelled));
        assertEquals(List.of(removed), byDirections("IT").stream().map(ApplicationDtoResponse::id).toList());
        assertEquals(removed, rated(expert).applications().get(0).application().id());
        assertEmptySuccess(server.leave(owner));
        assertTrue(byDirections("IT").isEmpty());
        assertTrue(rated(expert).applications().isEmpty());
    }

    @Test
    void expertDepartureRemovesTheirRatingEvenAfterReregistration() {
        String application = add("Заявка", "IT", 100);
        assertEmptySuccess(server.rateApplication(expert, rating(application, 5)));
        assertEmptySuccess(server.leave(expert));
        assertSuccess(registerExpert("expert", PASSWORD));
        expert = loginAndGetToken("expert", PASSWORD);
        assertTrue(rated(expert).applications().isEmpty());
        assertEquals(application, byDirections("IT").get(0).id());
        assertTrue(finish(100, 0).winners().isEmpty());
    }

    @Test
    void resultsUseAverageThenAmountAndSkipExpensiveApplications() {
        assertSuccess(registerExpert("expert2", PASSWORD));
        String secondExpert = loginAndGetToken("expert2", PASSWORD);
        String tooExpensive = add("Дорогая", "IT", 200);
        String sameAverageLarge = add("Крупная", "IT", 45);
        String sameAverageSmall = add("Малая", "IT", 30);
        String lowerAverage = add("Следующая", "IT", 20);
        String atThreshold = add("На пороге", "IT", 1);
        String canStillBeRated = add("Без оценки", "IT", 1);

        assertEmptySuccess(server.rateApplication(expert, rating(tooExpensive, 5)));
        assertEmptySuccess(server.rateApplication(expert, rating(sameAverageLarge, 5)));
        assertEmptySuccess(server.rateApplication(secondExpert, rating(sameAverageLarge, 3)));
        assertEmptySuccess(server.rateApplication(expert, rating(sameAverageSmall, 4)));
        assertEmptySuccess(server.rateApplication(expert, rating(lowerAverage, 4)));
        assertEmptySuccess(server.rateApplication(secondExpert, rating(lowerAverage, 3)));
        assertEmptySuccess(server.rateApplication(expert, rating(atThreshold, 3)));

        ContestResultsDtoResponse result = finish(100, 3);
        assertEquals(List.of(sameAverageSmall, sameAverageLarge, lowerAverage), result.winners().stream()
                .map(winner -> winner.application().id()).toList());
        assertEquals(3.5, result.winners().get(2).averageScore());
        assertEquals(new BigDecimal("5"), result.remainingBudget());

        assertError(server.addApplications(owner, batch(application("Новая", "IT", 1))), "Конкурс завершён");
        assertError(server.cancelApplication(owner, atThreshold), "Конкурс завершён");
        assertError(new Server().rateApplication(expert, rating(canStillBeRated, 5)), "Конкурс завершён");
        assertError(server.removeRating(expert, atThreshold), "Конкурс завершён");
        assertError(server.finishContest(finishJson(100, 3)), "Конкурс завершён");
        assertEquals(6, byDirections("IT").size());
    }

    @Test
    void sameAmountAndScoreProduceOneWinnerWhenBudgetFitsOnlyOne() {
        String first = add("Первая", "IT", 10);
        String second = add("Вторая", "IT", 10);
        assertEmptySuccess(server.rateApplication(expert, rating(first, 5)));
        assertEmptySuccess(server.rateApplication(expert, rating(second, 5)));
        assertError(server.finishContest(finishJson(-1, 0)), "Бюджет должен быть неотрицательным");
        assertError(server.finishContest(finishJson(10, 6)), "Порог должен быть числом от 0 до 5");

        ContestResultsDtoResponse result = finish(10, 0);
        assertEquals(1, result.winners().size());
        assertTrue(List.of(first, second).contains(result.winners().get(0).application().id()));
        assertEquals(BigDecimal.ZERO, result.remainingBudget());
    }

    private ApplicationDtoRequest application(String title, String direction, int amount) {
        return new ApplicationDtoRequest(title, "Описание", List.of(direction), BigDecimal.valueOf(amount));
    }

    private String batch(ApplicationDtoRequest... entries) {
        return gson.toJson(new ApplicationsDtoRequest(List.of(entries)));
    }

    private String add(String title, String direction, int amount) {
        var response = server.addApplications(owner, batch(application(title, direction, amount)));
        assertSuccess(response);
        return gson.fromJson(response.getResponseData(), ApplicationsDtoResponse.class).applications().get(0).id();
    }

    private String rating(String id, int score) {
        return gson.toJson(new RatingDtoRequest(id, score));
    }

    private List<ApplicationDtoResponse> byDirections(String... directions) {
        var response = server.getApplicationsByDirections(expert, gson.toJson(new DirectionsDtoRequest(List.of(directions))));
        assertSuccess(response);
        return gson.fromJson(response.getResponseData(), ApplicationsDtoResponse.class).applications();
    }

    private RatedApplicationsDtoResponse rated(String token) {
        var response = server.getRatedApplications(token);
        assertSuccess(response);
        return gson.fromJson(response.getResponseData(), RatedApplicationsDtoResponse.class);
    }

    private String finishJson(int budget, int threshold) {
        return gson.toJson(new FinishDtoRequest(BigDecimal.valueOf(budget), BigDecimal.valueOf(threshold)));
    }

    private ContestResultsDtoResponse finish(int budget, int threshold) {
        var response = server.finishContest(finishJson(budget, threshold));
        assertSuccess(response);
        return gson.fromJson(response.getResponseData(), ContestResultsDtoResponse.class);
    }
}
