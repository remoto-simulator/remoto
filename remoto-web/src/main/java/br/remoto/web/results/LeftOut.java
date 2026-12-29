package br.remoto.web.results;

import br.remoto.core.engine.OutputGroup;
import br.remoto.web.i18n.Messages;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * What the site says of an output that a run did not save by choice (issue #255), which is not the same as an
 * output that its scenario does not have: the first comes with another run, the second does not.
 */
public final class LeftOut {

    private LeftOut() {
    }

    /**
     * Why the output is not there, when it is of a group that the run left out; empty when the run left
     * nothing out, or the output is of none of those groups.
     *
     * @param leftOut the names of the groups, from the manifest of the run
     */
    public static Optional<String> message(List<String> leftOut, String output) {
        OutputGroup group = OutputGroup.of(output);
        return group == null || !leftOut.contains(group.key()) ? Optional.empty()
                : Optional.of(Messages.msg("results.leftOut", output, name(group.key())));
    }

    /** The groups in words, in the language of the page; empty when the run left nothing out. */
    public static String names(List<String> leftOut) {
        return leftOut.stream().map(LeftOut::name).collect(Collectors.joining("; "));
    }

    private static String name(String key) {
        return Messages.msg("js.run.save." + key);
    }
}
