package ru.psb.naumen.models;

import java.util.Arrays;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TaskState {
    // справа статус если дублируется в WF
    registered("Новая, Открыта"), // double
    GMinProgress("В работе, Разработка"), // double
    closed("Закрыта"), // double
    reviewSimple("TaskНа ревью"),
    formation("Формирование ТЗ"),
    tsReady("ТЗ готово"),
    decomposition("Оценка и декомпозиция"),
    development("Разработка"),
    testing("Оценка в разработке"),
    readyDev("Готова к тестированию"),
    readyTesting("Готова к тестированию"),
    implementReady("Готова к внедрению"),
    GMstopped("Остановлено"),
    // GMstopped("Остановлена")
    BTFormation("Готова к внедрению"),
    grade("Оценка"),
    blocked("Заблокировано"),
    PMquickEstimation("Экспресс-оценка"),
    PMforAnalysis("Готово к анализу"),
    PMspecificationDev("Составление ТЗ"),
    PMspecificationReady("ТЗ готово"),
    PMspecificationReview("Ревью ТЗ"),
    PMspecificationAgrem("Согласование ТЗ"),
    PMreadyForDev("Готово к разработке"),
    PMinReview("На ревью"),
    PMcodeReview("Ревью кода"),
    PMreadyForQA("Готово к тестированию"),
    PMqa("Тестирование"),
    PManalystAcceptance("Приемка аналитиком"),
    PMdocument("Документирование"),
    PMcustAcceptance("Приемка заказчиком"),
    PMreadyForBuild("Готово к сборке"),
    PMregressionTest("Регресс"),
    PMreadyForRelease("Готово в релиз"),
    PMdbCheck("Проверка ДИБ"),
    PMmigration("Внедрение"),
    PMclarification("Утончение"),
    PMestAndDecompose("Оценка и декомпозиция"),
    PMrejected("Отклонено"),
    PMreleaseCheck("Проверка релиза");

    private final String translation;

    public static String translate(String code) {
        return Arrays.stream(values())
                .filter(x -> x.name().equals(code))
                .findFirst()
                .map(TaskState::getTranslation)
                .orElse(code);
    }
}
