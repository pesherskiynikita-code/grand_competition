package academy.tochkavhoda.competition.daoimpl;

import academy.tochkavhoda.competition.dao.ContestDao;
import academy.tochkavhoda.competition.database.Database;
import academy.tochkavhoda.competition.model.GrantApplication;

import java.util.List;
import java.util.Map;

public class ContestDaoImpl implements ContestDao {
    private final Database database = Database.getInstance();

    @Override
    public void addApplications(List<GrantApplication> entries) {
        database.addApplications(entries);
    }

    @Override
    public GrantApplication findApplication(String id) {
        return database.findApplication(id);
    }

    @Override
    public List<GrantApplication> listApplications() {
        return database.listApplications();
    }

    @Override
    public void removeApplication(String id) {
        database.removeApplication(id);
    }

    @Override
    public void saveRating(String id, String expertLogin, int score) {
        database.saveRating(id, expertLogin, score);
    }

    @Override
    public boolean removeRating(String id, String expertLogin) {
        return database.removeRating(id, expertLogin);
    }

    @Override
    public Map<String, Integer> listRatings(String id) {
        return database.listRatings(id);
    }

    @Override
    public boolean isClosed() {
        return database.isContestClosed();
    }

    @Override
    public void closeContest() {
        database.closeContest();
    }
}
