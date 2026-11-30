package br.remoto.web.i18n;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Põe em toda página o que o seletor de idioma usa ({@link LangLinks#attributes}) e a versão do
 * ReMoto, que o cabeçalho mostra como o site antigo mostrava ("Current Version: 2.1").
 *
 * <p>As páginas de erro não passam por aqui, porque o tratamento de exceções monta o próprio
 * modelo: {@code PageExceptionHandler} e {@code NotFoundPage} chamam o {@code LangLinks} direto, e
 * não mostram a versão.
 */
@ControllerAdvice(basePackages = "br.remoto.web.ui")
class LocaleModelAdvice {

    private final LangLinks langLinks;
    private final String version;

    /**
     * A versão vem do pom pelo filtro de recursos do Spring Boot, e chega inteira à página: o
     * cabeçalho diz qual versão está no ar, não qual série. Num lançamento é exatamente a tag
     * ("4.1.0"), porque a CI recusa tag que não case com o pom e recusa publicar um SNAPSHOT; fora
     * de um lançamento é o que o pom disser, "4.1.0-SNAPSHOT" inclusive — e aí o sufixo é a própria
     * informação de que aquilo não é uma versão lançada.
     */
    LocaleModelAdvice(LangLinks langLinks, @Value("${remoto.version:}") String version) {
        this.langLinks = langLinks;
        this.version = version.trim();
    }

    @ModelAttribute
    void page(Model model, HttpServletRequest request) {
        model.addAllAttributes(langLinks.attributes(request));
        if (!version.isEmpty()) {
            model.addAttribute("appVersion", version);
        }
    }
}
