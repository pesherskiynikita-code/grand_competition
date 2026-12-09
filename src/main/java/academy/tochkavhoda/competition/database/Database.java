package academy.tochkavhoda.competition.database;

import academy.tochkavhoda.competition.exception.ServerErrorCode;
import academy.tochkavhoda.competition.exception.ServerException;
import academy.tochkavhoda.competition.model.GrantApplication;
import academy.tochkavhoda.competition.model.User;
import org.apache.commons.collections4.BidiMap;
import org.apache.commons.collections4.bidimap.DualHashBidiMap;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Хранилище всех данных сервера в оперативной памяти (синглтон).
 */
public final class Database {
    private static final Database INSTANCE = new Database();

    // логин -> пользователь
    private final Map<String, User> users = new HashMap<>();
    // токен <-> пользователь; у пользователя не больше одной активной сессии
    private final BidiMap<String, User> sessions = new DualHashBidiMap<>();

    private final Map<String, GrantApplication> applications = new LinkedHashMap<>();
    private final Map<String, Map<String, Integer>> ratings = new HashMap<>();
    private boolean contestClosed;

    private Database() {
    }

    public static Database getInstance() {
        return INSTANCE;
    }

    public void insertUser(User user) throws ServerException {
        if (users.putIfAbsent(user.getLogin(), user) != null) {
            throw new ServerException(ServerErrorCode.LOGIN_ALREADY_EXISTS);
        }
    }

    public User getUserByLogin(String login) {
        return users.get(login);
    }

    public User getUserByToken(String token) {
        return token == null ? null : sessions.get(token);
    }

    public String login(User user) {
        String token = UUID.randomUUID().toString();
        // BidiMap сам удаляет прежний токен этого пользователя
        sessions.put(token, user);
        return token;
    }

    public void logout(String token) {
        sessions.remove(token);
    }

    public void deleteUser(User user) {
        sessions.removeValue(user);
        String login = user.getLogin();
        for (GrantApplication application : listApplications()) {
            if (application.ownerLogin().equals(login)) {
                removeApplication(application.id());
            } else {
                removeRating(application.id(), login);
            }
        }
        users.remove(login);
    }


    public void addApplications(List<GrantApplication> entries) {
        for (GrantApplication entry : entries) {
            applications.put(entry.id(), entry);
            ratings.put(entry.id(), new HashMap<>());
        }
    }

    public GrantApplication findApplication(String id) {
        return applications.get(id);
    }

    public List<GrantApplication> listApplications() {
        return List.copyOf(applications.values());
    }

    public void removeApplication(String id) {
        applications.remove(id);
        ratings.remove(id);
    }

    public void saveRating(String id, String expertLogin, int score) {
        ratings.get(id).put(expertLogin, score);
    }

    public boolean removeRating(String id, String expertLogin) {
        return ratings.get(id).remove(expertLogin) != null;
    }

    public Map<String, Integer> listRatings(String id) {
        return Map.copyOf(ratings.get(id));
    }

    public boolean isContestClosed() {
        return contestClosed;
    }

    public void closeContest() {
        contestClosed = true;
    }

    public void clear() {
        applications.clear();
        ratings.clear();
        contestClosed = false;
        sessions.clear();
        users.clear();
    }
}
