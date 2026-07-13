package ru.psb.testit.metrics.data;

import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.Data;
import lombok.SneakyThrows;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.TypeDescription;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.Constructor;
import ru.psb.testit.metrics.models.ManagerProjects;

@Data
public class ProjectData {
    List<ManagerProjects> data;

    public static List<ManagerProjects> get() {
        return get(null);
    }

    @SneakyThrows
    public static List<ManagerProjects> get(String pathToData) {
        var constructor = new Constructor(ProjectData.class, new LoaderOptions());
        TypeDescription customTypeDescription = new TypeDescription(ProjectData.class);
        customTypeDescription.addPropertyParameters("data", ProjectData.class);
        Yaml yaml = new Yaml(constructor);
        InputStream inputStream;

        if (pathToData == null) {
            inputStream = defaultInput();
        } else {
            inputStream = new FileInputStream(pathToData);
        }

        ProjectData list = yaml.load(inputStream);
        return list.getData();
    }

    public static InputStream defaultInput() {
        return ProjectData.class.getClassLoader().getResourceAsStream("projects.yaml");
    }

    @SneakyThrows
    public static Path createYaml(List<String> projects, String managerName) {
        ProjectData data = new ProjectData();
        ManagerProjects managerProjects = new ManagerProjects();
        managerProjects.setManager(managerName);
        managerProjects.setProjects(projects);
        data.setData(List.of(managerProjects));

        TypeDescription customTypeDescription = new TypeDescription(ProjectData.class);
        customTypeDescription.addPropertyParameters("data", ProjectData.class);

        Yaml yaml = new Yaml();
        Path tempFile = Files.createTempFile("prefix-", "-suffix.yaml");
        FileWriter writer = new FileWriter(tempFile.toFile());
        yaml.dump(data, writer);
        return tempFile;
    }
}
