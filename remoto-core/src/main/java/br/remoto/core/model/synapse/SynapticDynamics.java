package br.remoto.core.model.synapse;

/**
 * Depressão ou facilitação de uma sinapse (Capek e Esplin, 1977; Kohn et al., 1995): a cada
 * disparo a condutância máxima cai (ou sobe) {@code variation} por cento e volta ao valor de
 * repouso com constante de tempo {@code tau} (ms).
 *
 * <p>A depressing synapse may have a second, fast component of its own ({@code fastTau} in ms and
 * {@code fastVariation} in percent, issue #163): a second factor that each spike lowers by
 * {@code fastVariation} percent and that recovers towards 1 with {@code fastTau}, multiplied with
 * the first, as the two depressions of Varela et al. (1997, J Neurosci 17:7926). Zero, the
 * default, is no second component.
 */
public record SynapticDynamics(Kind kind, double tau, double variation, double fastTau, double fastVariation) {

    public enum Kind { NONE, DEPRESSING, FACILITATING }

    /** Sem dinâmica: todo disparo tem a mesma condutância máxima. */
    public static final SynapticDynamics NONE = new SynapticDynamics(Kind.NONE, 0, 0);

    /** One component, as the original model. */
    public SynapticDynamics(Kind kind, double tau, double variation) {
        this(kind, tau, variation, 0, 0);
    }

    /** Whether the depression has the second, fast component. */
    public boolean fast() {
        return kind == Kind.DEPRESSING && fastVariation > 0 && fastTau > 0;
    }
}
