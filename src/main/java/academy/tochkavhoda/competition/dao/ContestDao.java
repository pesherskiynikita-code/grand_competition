package academy.tochkavhoda.competition.dao;

import academy.tochkavhoda.competition.model.GrantApplication;

import java.util.List;
import java.util.Map;

public interface ContestDao {
    void addApplications(List<GrantApplication> entries);

    GrantApplication findApplication(String id);

    List<GrantApplication> listApplications();

    void removeApplication(String id);

    void saveRating(String id, String expertLogin, int score);

    boolean removeRating(String id, String expertLogin);

    Map<String, Integer> listRatings(String id);

    boolean isClosed();

    void closeContest();
}
