package br.remoto.web.api;

import br.remoto.web.config.RemotoProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;


/**
 * O que as páginas do site descritivo, que são estáticas, precisam saber da instalação.
 *
 * <p>São duas coisas. A versão no ar, que o cabeçalho das páginas mostra ao lado do nome: o site
 * é um só, o da versão que este servidor roda, e quem o lê precisa saber qual é (as versões
 * anteriores ficam nas etiquetas do GitHub e no Zenodo, com a documentação de cada uma). E o
 * endereço de contato. O site monta {@code remoto@<domínio>} a partir do domínio em
 * que está servido ({@code docs/assets/site.js}), o que serve a maior parte dos casos e mantém o
 * endereço fora do repositório; quem instala em um domínio cuja caixa não é essa, ou prefere não
 * publicar endereço nenhum, preenche {@code REMOTO_CONTACT_EMAIL} e as páginas passam a usar o
 * que estiver ali.
 *
 * <p>As páginas pedem isto uma vez e seguem sem ele se não vier resposta: numa cópia no GitHub
 * Pages não há aplicação nenhuma atrás, e lá vale o que o site deduz sozinho.
 */
@Tag(name = "Site")
@RestController
class SiteInfoController {

    /**
     * @param contactEmail vazio = o site decide pelo domínio, como sempre fez
     * @param version      a versão do ReMoto no ar, inteira ("4.1.1", ou "4.2.0-SNAPSHOT" fora de
     *                     um lançamento), como no cabeçalho do simulador
     */
    record SiteInfo(String contactEmail, String version) {
    }

    private final RemotoProperties props;
    private final String version;

    SiteInfoController(RemotoProperties props, @Value("${remoto.version:}") String version) {
        this.props = props;
        this.version = version.trim();
    }

    @Operation(summary = "What the static site pages need to know about this installation",
            description = "The version of ReMoto this server runs, and the contact e-mail configured for this"
                    + " installation, if any. An empty e-mail means the pages keep building it from the domain"
                    + " they are served from.")
    // Sem cache: é um pedido minúsculo, e quem muda a configuração e reinicia espera ver a
    // mudança na próxima visita, não dali a uma hora.
    @GetMapping("/api/site")
    SiteInfo site() {
        String email = props.contactEmail() == null ? "" : props.contactEmail().trim();
        return new SiteInfo(email, version);
    }
}
