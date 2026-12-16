package academy.tochkavhoda.competition.service;

import academy.tochkavhoda.competition.dao.ContestDao;
import academy.tochkavhoda.competition.dao.UserDao;
import academy.tochkavhoda.competition.daoimpl.ContestDaoImpl;
import academy.tochkavhoda.competition.daoimpl.UserDaoImpl;
import academy.tochkavhoda.competition.dto.request.ApplicationDtoRequest;
import academy.tochkavhoda.competition.dto.request.ApplicationIdDtoRequest;
import academy.tochkavhoda.competition.dto.request.ApplicationsDtoRequest;
import academy.tochkavhoda.competition.dto.request.DirectionsDtoRequest;
import academy.tochkavhoda.competition.dto.request.FinishDtoRequest;
import academy.tochkavhoda.competition.dto.request.RatingDtoRequest;
import academy.tochkavhoda.competition.dto.response.ApplicationDtoResponse;
import academy.tochkavhoda.competition.dto.response.ApplicationsDtoResponse;
import academy.tochkavhoda.competition.dto.response.ContestResultsDtoResponse;
import academy.tochkavhoda.competition.dto.response.EmptySuccessDtoResponse;
import academy.tochkavhoda.competition.dto.response.RatedApplicationDtoResponse;
import academy.tochkavhoda.competition.dto.response.RatedApplicationsDtoResponse;
import academy.tochkavhoda.competition.dto.response.WinnerDtoResponse;
import academy.tochkavhoda.competition.exception.ServerException;
import academy.tochkavhoda.competition.model.Expert;
import academy.tochkavhoda.competition.model.GrantApplication;
import academy.tochkavhoda.competition.model.Participant;
import academy.tochkavhoda.competition.model.User;
import academy.tochkavhoda.competition.server.ServerResponse;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static academy.tochkavhoda.competition.exception.ServerErrorCode.*;
import static academy.tochkavhoda.competition.service.ServiceUtils.*;

public class ContestService {
    private final ContestDao contestDao = new ContestDaoImpl();
    private final UserDao userDao = new UserDaoImpl();

    public ServerResponse addApplications(String token, String json) {
        try {
            Participant participant = requireRole(token, Participant.class);
            requireOpen();
            ApplicationsDtoRequest request = getClassFromJson(json, ApplicationsDtoRequest.class);
            if (request.applications() == null || request.applications().isEmpty()) {
                throw new ServerException(EMPTY_APPLICATIONS);
            }
            List<GrantApplication> entries = new ArrayList<>();
            for (ApplicationDtoRequest item : request.applications()) {
                validate(item);
                entries.add(new GrantApplication(UUID.randomUUID().toString(), participant.getLogin(),
                        item.title(), item.description(), item.directions(), item.amount()));
            }
            // Записываем пакет только после проверки всех заявок.
            contestDao.addApplications(entries);
            return success(new ApplicationsDtoResponse(entries.stream().map(ContestService::toDto).toList()));
        } catch (ServerException e) {
            return error(e);
        }
    }

    public ServerResponse cancelApplication(String token, String json) {
        try {
            Participant participant = requireRole(token, Participant.class);
            requireOpen();
            ApplicationIdDtoRequest request = getClassFromJson(json, ApplicationIdDtoRequest.class);
            GrantApplication application = findApplication(request.applicationId());
            if (!application.ownerLogin().equals(participant.getLogin())) {
                throw new ServerException(NOT_OWNER);
            }
            contestDao.removeApplication(application.id());
            return success(new EmptySuccessDtoResponse());
        } catch (ServerException e) {
            return error(e);
        }
    }

    public ServerResponse rateApplication(String token, String json) {
        try {
            Expert expert = requireRole(token, Expert.class);
            requireOpen();
            RatingDtoRequest request = getClassFromJson(json, RatingDtoRequest.class);
            if (request.score() == null || request.score() < 1 || request.score() > 5) {
                throw new ServerException(WRONG_SCORE);
            }
            GrantApplication application = findApplication(request.applicationId());
            if (Collections.disjoint(expert.getDirections(), application.directions())) {
                throw new ServerException(APPLICATION_OUTSIDE_EXPERTISE);
            }
            contestDao.saveRating(application.id(), expert.getLogin(), request.score());
            return success(new EmptySuccessDtoResponse());
        } catch (ServerException e) {
            return error(e);
        }
    }

    public ServerResponse removeRating(String token, String json) {
        try {
            Expert expert = requireRole(token, Expert.class);
            requireOpen();
            ApplicationIdDtoRequest request = getClassFromJson(json, ApplicationIdDtoRequest.class);
            GrantApplication application = findApplication(request.applicationId());
            if (!contestDao.removeRating(application.id(), expert.getLogin())) {
                throw new ServerException(RATING_NOT_FOUND);
            }
            return success(new EmptySuccessDtoResponse());
        } catch (ServerException e) {
            return error(e);
        }
    }

    public ServerResponse getApplicationsByDirections(String token, String json) {
        try {
            Expert expert = requireRole(token, Expert.class);
            DirectionsDtoRequest request = getClassFromJson(json, DirectionsDtoRequest.class);
            validateDirections(request.directions());
            if (!expert.getDirections().containsAll(request.directions())) {
                throw new ServerException(WRONG_DIRECTIONS);
            }
            List<ApplicationDtoResponse> result = new ArrayList<>();
            for (GrantApplication application : contestDao.listApplications()) {
                if (!Collections.disjoint(request.directions(), application.directions())) {
                    result.add(toDto(application));
                }
            }
            return success(new ApplicationsDtoResponse(result));
        } catch (ServerException e) {
            return error(e);
        }
    }

    public ServerResponse getRatedApplications(String token) {
        try {
            Expert expert = requireRole(token, Expert.class);
            List<RatedApplicationDtoResponse> result = new ArrayList<>();
            for (GrantApplication application : contestDao.listApplications()) {
                Integer score = contestDao.listRatings(application.id()).get(expert.getLogin());
                if (score != null) {
                    result.add(new RatedApplicationDtoResponse(toDto(application), score));
                }
            }
            return success(new RatedApplicationsDtoResponse(result));
        } catch (ServerException e) {
            return error(e);
        }
    }

    public ServerResponse finishContest(String json) {
        try {
            requireOpen();
            FinishDtoRequest request = getClassFromJson(json, FinishDtoRequest.class);
            validate(request);
            List<RankedApplication> ranking = new ArrayList<>();
            for (GrantApplication application : contestDao.listApplications()) {
                Map<String, Integer> scores = contestDao.listRatings(application.id());
                if (!scores.isEmpty()) {
                    long sum = 0;
                    for (int score : scores.values()) {
                        sum += score;
                    }
                    ranking.add(new RankedApplication(application, sum, scores.size()));
                }
            }

            // Сортировка списка стабильна, поэтому случайность сохраняется только при полном равенстве.
            Collections.shuffle(ranking);
            ranking.sort(ContestService::compareRank);
            BigDecimal remaining = request.budget();
            List<WinnerDtoResponse> winners = new ArrayList<>();
            for (RankedApplication entry : ranking) {
                BigDecimal thresholdSum = request.threshold().multiply(BigDecimal.valueOf(entry.count()));
                if (BigDecimal.valueOf(entry.sum()).compareTo(thresholdSum) <= 0) {
                    break;
                }
                BigDecimal amount = entry.application().amount();
                if (amount.compareTo(remaining) <= 0) {
                    remaining = remaining.subtract(amount);
                    winners.add(new WinnerDtoResponse(toDto(entry.application()), (double) entry.sum() / entry.count()));
                }
            }
            contestDao.closeContest();
            return success(new ContestResultsDtoResponse(winners, remaining));
        } catch (ServerException e) {
            return error(e);
        }
    }

    private static int compareRank(RankedApplication first, RankedApplication second) {
        // Сравниваем дроби по перекрёстным произведениям без округления.
        BigDecimal left = BigDecimal.valueOf(second.sum()).multiply(BigDecimal.valueOf(first.count()));
        BigDecimal right = BigDecimal.valueOf(first.sum()).multiply(BigDecimal.valueOf(second.count()));
        int byAverage = left.compareTo(right);
        if (byAverage != 0) {
            return byAverage;
        }
        return first.application().amount().compareTo(second.application().amount());
    }

    private <T extends User> T requireRole(String token, Class<T> role) throws ServerException {
        User user = userDao.getByToken(token);
        if (user == null) {
            throw new ServerException(WRONG_TOKEN);
        }
        if (!role.isInstance(user)) {
            throw new ServerException(WRONG_ROLE);
        }
        return role.cast(user);
    }

    private GrantApplication findApplication(String id) throws ServerException {
        checkNotBlank(id, EMPTY_APPLICATION_ID);
        GrantApplication application = contestDao.findApplication(id);
        if (application == null) {
            throw new ServerException(APPLICATION_NOT_FOUND);
        }
        return application;
    }

    private void requireOpen() throws ServerException {
        if (contestDao.isClosed()) {
            throw new ServerException(CONTEST_CLOSED);
        }
    }

    private static void validate(ApplicationDtoRequest request) throws ServerException {
        if (request == null) {
            throw new ServerException(WRONG_JSON);
        }
        checkNotBlank(request.title(), EMPTY_TITLE);
        checkNotBlank(request.description(), EMPTY_DESCRIPTION);
        validateDirections(request.directions());
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new ServerException(WRONG_AMOUNT);
        }
    }

    private static void validate(FinishDtoRequest request) throws ServerException {
        if (request.budget() == null || request.budget().signum() < 0) {
            throw new ServerException(WRONG_BUDGET);
        }
        if (request.threshold() == null || request.threshold().signum() < 0
                || request.threshold().compareTo(BigDecimal.valueOf(5)) > 0) {
            throw new ServerException(WRONG_THRESHOLD);
        }
    }

    private static void validateDirections(List<String> directions) throws ServerException {
        if (directions == null || directions.isEmpty()) {
            throw new ServerException(EMPTY_DIRECTIONS);
        }
        for (String direction : directions) {
            checkNotBlank(direction, EMPTY_DIRECTION);
        }
    }

    private static ApplicationDtoResponse toDto(GrantApplication application) {
        return new ApplicationDtoResponse(application.id(), application.ownerLogin(), application.title(),
                application.description(), application.directions(), application.amount());
    }

    private record RankedApplication(GrantApplication application, long sum, int count) {
    }
}
