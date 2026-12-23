package br.remoto.cli;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.storage.JsonCodec;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;

@Command(name = "validate", description = "Checks whether one or more JSON scenarios are valid.")
final class ValidateCommand implements Callable<Integer> {

    @Parameters(arity = "1..*", description = "JSON files of scenarios")
    List<Path> files;

    @Override
    public Integer call() {
        JsonCodec json = new JsonCodec();
        int invalid = 0;
        for (Path file : files) {
            List<String> errors;
            String former = RemotoCli.former(file);
            try {
                errors = former != null ? List.of(former) : ScenarioValidator.validate(json.read(file, Scenario.class));
            } catch (RuntimeException e) {
                errors = List.of("could not be read: " + e.getMessage());
            }
            if (errors.isEmpty()) {
                System.out.println("ok      " + file);
            } else {
                invalid++;
                System.out.println("invalid " + file);
                errors.forEach(e -> System.out.println("        - " + e));
            }
        }
        return invalid == 0 ? 0 : 2;
    }
}
