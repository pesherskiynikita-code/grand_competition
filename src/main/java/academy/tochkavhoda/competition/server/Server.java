package academy.tochkavhoda.competition.server;

import academy.tochkavhoda.competition.service.ParticipantService;
import academy.tochkavhoda.competition.service.ExpertService;
import academy.tochkavhoda.competition.service.UserService;
import academy.tochkavhoda.competition.service.ContestService;
import academy.tochkavhoda.competition.service.DebugService;

public class Server {
    // Все экземпляры Server работают с одной базой. Запрос выполняется целиком под общей блокировкой.
    private static final Object REQUEST_LOCK = new Object();

    private final ParticipantService participantService = new ParticipantService();
    private final ExpertService expertService = new ExpertService();
    private final UserService userService = new UserService();
    private final ContestService contestService = new ContestService();
    private final DebugService debugService = new DebugService();

    public ServerResponse registerParticipant(String requestJson) {
        synchronized (REQUEST_LOCK) {
            return participantService.registerParticipant(requestJson);
        }
    }

    public ServerResponse registerExpert(String requestJson) {
        synchronized (REQUEST_LOCK) {
            return expertService.registerExpert(requestJson);
        }
    }

    public ServerResponse login(String requestJson) {
        synchronized (REQUEST_LOCK) {
            return userService.login(requestJson);
        }
    }

    public ServerResponse logout(String token) {
        synchronized (REQUEST_LOCK) {
            return userService.logout(token);
        }
    }

    public ServerResponse leave(String token) {
        synchronized (REQUEST_LOCK) {
            return userService.leave(token);
        }
    }

    public ServerResponse addApplications(String token, String requestJson) {
        synchronized (REQUEST_LOCK) {
            return contestService.addApplications(token, requestJson);
        }
    }

    public ServerResponse cancelApplication(String token, String applicationId) {
        synchronized (REQUEST_LOCK) {
            return contestService.cancelApplication(token, applicationId);
        }
    }

    public ServerResponse rateApplication(String token, String requestJson) {
        synchronized (REQUEST_LOCK) {
            return contestService.rateApplication(token, requestJson);
        }
    }

    public ServerResponse removeRating(String token, String applicationId) {
        synchronized (REQUEST_LOCK) {
            return contestService.removeRating(token, applicationId);
        }
    }

    public ServerResponse getApplicationsByDirections(String token, String requestJson) {
        synchronized (REQUEST_LOCK) {
            return contestService.getApplicationsByDirections(token, requestJson);
        }
    }

    public ServerResponse getRatedApplications(String token) {
        synchronized (REQUEST_LOCK) {
            return contestService.getRatedApplications(token);
        }
    }

    /** Подведение итогов организатором из управляющего кода. */
    public ServerResponse finishContest(String requestJson) {
        synchronized (REQUEST_LOCK) {
            return contestService.finishContest(requestJson);
        }
    }

    /** Служебная очистка для тестов. */
    public ServerResponse clearDatabase() {
        synchronized (REQUEST_LOCK) {
            return debugService.clear();
        }
    }
}
