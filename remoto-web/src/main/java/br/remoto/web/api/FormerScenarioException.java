package br.remoto.web.api;

import br.remoto.storage.scenario.FormerScenarios;
import br.remoto.web.i18n.Messages;

import java.util.NoSuchElementException;

/**
 * A public scenario that is not in this version any more was asked for (issue #195). The message says
 * what to use instead and the last release that has it. The API answers 410; a page shows the message.
 */
public final class FormerScenarioException extends NoSuchElementException {

    private final transient FormerScenarios.Former former;

    FormerScenarioException(FormerScenarios.Former former) {
        super(Messages.msg("scenario.public.withdrawn", former.id(), former.code(), former.use(), former.lastRelease()));
        this.former = former;
    }

    FormerScenarios.Former former() {
        return former;
    }
}
