package br.remoto.web.api;

import br.remoto.storage.scenario.FormerScenarios;
import br.remoto.web.i18n.Messages;

import java.util.NoSuchElementException;

/**
 * An id that no public scenario has any more was asked for: that of one that left (issue #195) or was
 * renamed (issue #193). The message says what to use now and the last release that has it. The API answers 410; a page shows the message.
 */
public final class FormerScenarioException extends NoSuchElementException {

    private final transient FormerScenarios.Former former;

    FormerScenarioException(FormerScenarios.Former former) {
        super(Messages.msg(former.renamed() ? "scenario.public.renamed" : "scenario.public.withdrawn", former.id(), former.code(), former.use(), former.lastRelease()));
        this.former = former;
    }

    FormerScenarios.Former former() {
        return former;
    }
}
