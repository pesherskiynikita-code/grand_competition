package academy.tochkavhoda.competition;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

public class TestRegisterParticipant extends TestBase {

    @Test
    public void testRegisterParticipant() {
        assertEmptySuccess(registerParticipant("Иван", "Петров", "ООО Ромашка", "ivan_petrov", "secret123"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abcd", "Login_2024", "a_very_long_login_of_32_symbols_"})
    public void testRegisterParticipantValidLogins(String login) {
        assertEmptySuccess(registerParticipant(login, "secret123"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    public void testRegisterParticipantEmptyFirstName(String firstName) {
        assertError(registerParticipant(firstName, "Петров", "ООО Ромашка", "ivan_petrov", "secret123"),
                "Имя не может быть пустым");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    public void testRegisterParticipantEmptyLastName(String lastName) {
        assertError(registerParticipant("Иван", lastName, "ООО Ромашка", "ivan_petrov", "secret123"),
                "Фамилия не может быть пустой");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    public void testRegisterParticipantEmptyCompanyName(String companyName) {
        assertError(registerParticipant("Иван", "Петров", companyName, "ivan_petrov", "secret123"),
                "Название фирмы не может быть пустым");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "a_very_long_login_of_33_symbols__", "логин", "ivan-petrov", "ivan petrov", "ivan@mail"})
    public void testRegisterParticipantWrongLogin(String login) {
        assertError(registerParticipant(login, "secret123"), "Логин должен содержать от 4 до 32 символов: латинские буквы, цифры или _");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc1234", "onlyletters", "1234567890", "        "})
    public void testRegisterParticipantWrongPassword(String password) {
        assertError(registerParticipant("ivan_petrov", password), "Пароль должен содержать не менее 8 символов, хотя бы одну букву и одну цифру");
    }

    @Test
    public void testRegisterParticipantDuplicateLogin() {
        assertEmptySuccess(registerParticipant("ivan_petrov", "secret123"));
        assertError(registerParticipant("ivan_petrov", "other4567"), "Пользователь с таким логином уже существует");
    }

    @Test
    public void testRegisterParticipantLoginTakenByExpert() {
        assertEmptySuccess(registerExpert("anna_s", "secret123"));
        assertError(registerParticipant("anna_s", "secret123"), "Пользователь с таким логином уже существует");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "{bad json", "[1, 2]", "null", "\"text\""})
    public void testRegisterParticipantWrongJson(String json) {
        assertError(server.registerParticipant(json), "Некорректный JSON-запрос");
    }
}
