package academy.tochkavhoda.competition;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TestRegisterExpert extends TestBase {

    @Test
    public void testRegisterExpert() {
        assertEmptySuccess(registerExpert("Анна", "Сидорова", List.of("IT", "Экология"), "anna_s", "secret123"));
    }

    @Test
    public void testRegisterExpertOneDirection() {
        assertEmptySuccess(registerExpert("Анна", "Сидорова", List.of("Медицина"), "anna_s", "secret123"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    public void testRegisterExpertEmptyFirstName(String firstName) {
        assertError(registerExpert(firstName, "Сидорова", List.of("IT"), "anna_s", "secret123"),
                "Имя не может быть пустым");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    public void testRegisterExpertEmptyLastName(String lastName) {
        assertError(registerExpert("Анна", lastName, List.of("IT"), "anna_s", "secret123"),
                "Фамилия не может быть пустой");
    }

    @Test
    public void testRegisterExpertNullDirections() {
        assertError(registerExpert("Анна", "Сидорова", null, "anna_s", "secret123"),
                "Список направлений не может быть пустым");
    }

    @Test
    public void testRegisterExpertEmptyDirections() {
        assertError(registerExpert("Анна", "Сидорова", new ArrayList<>(), "anna_s", "secret123"),
                "Список направлений не может быть пустым");
    }

    @Test
    public void testRegisterExpertBlankDirection() {
        assertError(registerExpert("Анна", "Сидорова", List.of("IT", "  "), "anna_s", "secret123"),
                "Название направления не может быть пустым");
    }

    @Test
    public void testRegisterExpertNullDirection() {
        assertError(registerExpert("Анна", "Сидорова", Arrays.asList("IT", null), "anna_s", "secret123"),
                "Название направления не может быть пустым");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "a_very_long_login_of_33_symbols__", "эксперт", "anna.s"})
    public void testRegisterExpertWrongLogin(String login) {
        assertError(registerExpert(login, "secret123"), "Логин должен содержать от 4 до 32 символов: латинские буквы, цифры или _");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc1234", "onlyletters", "1234567890"})
    public void testRegisterExpertWrongPassword(String password) {
        assertError(registerExpert("anna_s", password), "Пароль должен содержать не менее 8 символов, хотя бы одну букву и одну цифру");
    }

    @Test
    public void testRegisterExpertDuplicateLogin() {
        assertEmptySuccess(registerExpert("anna_s", "secret123"));
        assertError(registerExpert("anna_s", "secret123"), "Пользователь с таким логином уже существует");
    }

    @Test
    public void testRegisterExpertLoginTakenByParticipant() {
        assertEmptySuccess(registerParticipant("ivan_petrov", "secret123"));
        assertError(registerExpert("ivan_petrov", "secret123"), "Пользователь с таким логином уже существует");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"{bad json", "{\"directions\": \"IT\"}"})
    public void testRegisterExpertWrongJson(String json) {
        assertError(server.registerExpert(json), "Некорректный JSON-запрос");
    }
}
