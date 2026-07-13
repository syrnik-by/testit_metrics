### Обновление РМ АТ в разбиение по периоду

### Расположение - [all-projects-period](./../all-projects-period)

Расположение back [project](./../all-projects-period)
Расположение ui [projects](./../period-ui)

[Утилита в кмс](https://kms.headoffice.psbank.local/content/space/1204/folder/2809/article/721280)

Показывает динамику изменения состояния РМ в рамках заданных периода и промежутков

Параметры:
1. даты, за которые собираются обновления, проект
2. период
3. файл с проектами аналогичный [projects](/core/src/main/resources/projects.yaml)

Если параметры отсутствуют, то запускается по всем проектам (данные о проектах "захардкожены" в ресурсах)

Пример запуска с Jar-файлом
```
java -Djavax.net.ssl.trustStore=/home/malofeevev@headoffice.psbank.local/.gradle/jssecacerts -D"TEST_IT_PATH=" -jar /home/malofeevev@headoffice.psbank.local/git/libs/testit-metrics-builder/all-projects-period/build/libs/all-projects-period-1.2.1-SNAPSHOT-all.jar 01.01.2025 02.07.2025 0-1-0 pathToProjects.yaml
```
Аргументы
1. файл с jssecacerts
2. путь до папки с properties
3. аргументы из п. Параметры