package academy.tochkavhoda.competition;

import academy.tochkavhoda.competition.dto.request.ApplicationDtoRequest;
import academy.tochkavhoda.competition.dto.request.ApplicationIdDtoRequest;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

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
        assertEmptySuccess(server.removeRating(expert, idJson(it)));
        assertTrue(rated(expert).applications().isEmpty());
        assertEquals(4, rated(secondExpert).applications().get(0).score());
        assertError(server.removeRating(expert, idJson(it)), "Оценка не найдена");
    }

    @Test
    void cancellationAndParticipantDepartureRemoveApplicationsAndRatings() {
        assertSuccess(registerParticipant("other", PASSWORD));
        String other = loginAndGetToken("other", PASSWORD);
        String cancelled = add("Отменяемая", "IT", 100);
        String removed = add("Удаляемая", "IT", 100);
        assertEmptySuccess(server.rateApplication(expert, rating(cancelled, 5)));
        assertEmptySuccess(server.rateApplication(expert, rating(removed, 5)));

        assertError(server.cancelApplication(other, idJson(cancelled)), "Отменить заявку может только её автор");
        assertEmptySuccess(server.cancelApplication(owner, idJson(cancelled)));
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
        assertError(server.cancelApplication(owner, idJson(atThreshold)), "Конкурс завершён");
        assertError(new Server().rateApplication(expert, rating(canStillBeRated, 5)), "Конкурс завершён");
        assertError(server.removeRating(expert, idJson(atThreshold)), "Конкурс завершён");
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

    @Test
    void rawIdDoesNotCancelApplicationOrRemoveRating() {
        String id = add("Сайт", "IT", 100);
        assertEmptySuccess(server.rateApplication(expert, rating(id, 4)));
        assertError(server.removeRating(expert, id), "Некорректный JSON-запрос");
        assertError(server.cancelApplication(owner, id), "Некорректный JSON-запрос");
        assertEquals(4, rated(expert).applications().get(0).score());
        assertEquals(id, byDirections("IT").get(0).id());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"{", "[]", "null", "\"abc\""})
    void invalidIdRequestIsRejected(String json) {
        assertError(server.cancelApplication(owner, json), "Некорректный JSON-запрос");
        assertError(server.removeRating(expert, json), "Некорректный JSON-запрос");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void applicationIdIsRequired(String id) {
        String error = "Идентификатор заявки не может быть пустым";
        assertError(server.cancelApplication(owner, idJson(id)), error);
        assertError(server.removeRating(expert, idJson(id)), error);
        assertError(server.rateApplication(expert, rating(id, 4)), error);
    }

    @Test
    void unknownApplicationCannotBeCancelledOrHaveRatingRemoved() {
        String json = idJson("unknown");
        assertError(server.cancelApplication(owner, json), "Заявка не найдена");
        assertError(server.removeRating(expert, json), "Заявка не найдена");
    }

    @Test
    void cancellationAndRatingRemovalCheckTokenAndRole() {
        String json = idJson(add("Сайт", "IT", 100));
        assertError(server.cancelApplication(null, json), "Недействительный токен");
        assertError(server.removeRating("invalid", json), "Недействительный токен");
        assertError(server.cancelApplication(expert, json), "Операция недоступна для этой роли");
        assertError(server.removeRating(owner, json), "Операция недоступна для этой роли");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void titleAndDescriptionAreRequired(String text) {
        var noTitle = application(text, "IT", 1);
        var noDescription = new ApplicationDtoRequest("Сайт", text, List.of("IT"), BigDecimal.ONE);
        assertError(server.addApplications(owner, batch(noTitle)), "Название заявки не может быть пустым");
        assertError(server.addApplications(owner, batch(noDescription)), "Описание заявки не может быть пустым");
        assertTrue(byDirections("IT").isEmpty());
    }

    @Test
    void batchSurvivesLogoutAndLogin() {
        var response = server.addApplications(owner, batch(
                application("Сайт", "IT", 10), application("Лес", "Экология", 20)));
        assertSuccess(response);
        var submitted = gson.fromJson(response.getResponseData(), ApplicationsDtoResponse.class).applications();
        assertEquals(2, submitted.size());
        assertEmptySuccess(server.logout(owner));
        owner = loginAndGetToken("owner", PASSWORD);
        assertEquals(submitted, byDirections("IT", "Экология"));
        assertEmptySuccess(server.cancelApplication(owner, idJson(submitted.get(0).id())));
        assertEquals(List.of(submitted.get(1)), byDirections("IT", "Экология"));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 6})
    void invalidScoreDoesNotReplacePreviousRating(int score) {
        String id = add("Сайт", "IT", 10);
        assertEmptySuccess(server.rateApplication(expert, rating(id, 5)));
        assertError(server.rateApplication(expert, rating(id, score)), "Оценка должна быть целым числом от 1 до 5");
        assertEquals(5, rated(expert).applications().get(0).score());
    }

    @Test
    void emptyContestKeepsFullBudget() {
        var result = finish(100, 0);
        assertTrue(result.winners().isEmpty());
        assertEquals(BigDecimal.valueOf(100), result.remainingBudget());
    }

    @Test
    void zeroBudgetCannotFundEvenTopRatedApplication() {
        String id = add("Сайт", "IT", 1);
        assertEmptySuccess(server.rateApplication(expert, rating(id, 5)));
        var result = finish(0, 0);
        assertTrue(result.winners().isEmpty());
        assertEquals(BigDecimal.ZERO, result.remainingBudget());
    }

    @Test
    void fractionalAmountsFitBudgetExactly() {
        var first = new ApplicationDtoRequest("Сайт", "Описание", List.of("IT"), new BigDecimal("0.10"));
        var second = new ApplicationDtoRequest("Блог", "Описание", List.of("IT"), new BigDecimal("0.20"));
        assertSuccess(server.addApplications(owner, batch(first, second)));
        for (var entry : byDirections("IT")) {
            assertEmptySuccess(server.rateApplication(expert, rating(entry.id(), 5)));
        }
        String json = gson.toJson(new FinishDtoRequest(new BigDecimal("0.30"), BigDecimal.ZERO));
        var response = server.finishContest(json);
        assertSuccess(response);
        var result = gson.fromJson(response.getResponseData(), ContestResultsDtoResponse.class);
        assertEquals(2, result.winners().size());
        assertEquals(0, result.remainingBudget().signum());
    }

    private String idJson(String id) {
        return gson.toJson(new ApplicationIdDtoRequest(id));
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
