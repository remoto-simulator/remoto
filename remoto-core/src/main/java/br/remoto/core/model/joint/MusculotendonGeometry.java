package br.remoto.core.model.joint;

/**
 * Comprimento do musculotendão e braço de momento no tornozelo dos músculos do tríceps sural (SOL,
 * MG, LG) e do tibial anterior (TA), por polinômios de 4º grau no ângulo do tornozelo (graus).
 *
 * <p>Os do MG e do LG dependem do joelho: os coeficientes existem para joelho em 0 e em 90; com
 * outro valor, comprimento e braço ficam 0. Para um músculo desconhecido, os valores anteriores ficam.
 *
 * <p>The knee angle is compared with 0 and with 90, and, as in the original, its unit depends on the
 * joint model: the position task and the inverted pendulum give it in degrees, and there the knee has
 * coefficients at 0 and at 90 degrees; the isometric and the imposed-angle ankle give it in radians,
 * and there only the straight knee (0) has them.
 *
 * <p>The polynomials are fits to the leg model of Arnold et al. (2010, Ann Biomed Eng 38:269), made
 * by L. A. Elias on 2012-05-31; they are not a measurement (MODEL-NOTES.md, section 23.11). The moment
 * arm is the derivative of the length by the angle, so the scale of the moment arm (scenario setting
 * "momentArmScale", issue #176) also scales the change of length from the neutral ankle; the length at
 * 0 degrees stays. With a scale of 1 nothing is computed besides the polynomials.
 */
public final class MusculotendonGeometry {

    private final String cdMuscle;

    private final double momentArmScale;

    private double length;
    private double momentArm;

    public MusculotendonGeometry(String cdMuscle) {
        this(cdMuscle, 1);
    }

    /** @param momentArmScale the factor of the moment arm and of the change of length from 0 degrees */
    public MusculotendonGeometry(String cdMuscle, double momentArmScale) {
        this.cdMuscle = cdMuscle;
        this.momentArmScale = momentArmScale;
    }

    /** Atualiza o comprimento (m) para os ângulos do tornozelo (graus) e do joelho. */
    public void updateLength(double ankleAngle, double kneeAngle) {
        polynomialLength(ankleAngle, kneeAngle);
        if (momentArmScale != 1) {
            double atAngle = length;
            polynomialLength(0, kneeAngle);
            length = length + momentArmScale * (atAngle - length);
        }
    }

    private void polynomialLength(double ankleAngle, double kneeAngle) {
                
        if(cdMuscle.equals("SOL")){

            length =    9.2739 * StrictMath.pow(10, -11) * StrictMath.pow(ankleAngle, 4) - 
                        3.1478 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) - 
                        2.2431 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                        7.2186 * StrictMath.pow(10, -4) * ankleAngle + 
                        0.32284;
        }
        else if(cdMuscle.equals("MG")){
            if(kneeAngle == 0){
                length =    7.3492 * StrictMath.pow(10, -11) * StrictMath.pow(ankleAngle, 4) - 
                            3.4959 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) - 
                            1.1328 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                            7.4794 * StrictMath.pow(10, -4) * ankleAngle + 
                            0.46349;

            }
            else if(kneeAngle == 90){
                length =    7.3209 * StrictMath.pow(10, -11) * StrictMath.pow(ankleAngle, 4) - 
                            3.4982 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) - 
                            1.1266 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                            7.4750 * StrictMath.pow(10, -4) * ankleAngle + 
                            0.42343;
            }
            else
                length = 0;
        }
        else if(cdMuscle.equals("LG")){
            if(kneeAngle == 0){
                length =    7.6451 * StrictMath.pow(10, -11) * StrictMath.pow(ankleAngle, 4) - 
                            3.5529 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) - 
                            1.2491 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                            7.6234 * StrictMath.pow(10, -4) * ankleAngle + 
                            0.45515;
            }
            else if(kneeAngle == 90){
                length =     7.6452 * StrictMath.pow(10, -11) * StrictMath.pow(ankleAngle, 4) - 
                            3.5540 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) - 
                            1.2478 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                            7.6228 * StrictMath.pow(10, -4) * ankleAngle + 
                            0.41375;
            }
            else
                length = 0;
        }
        else if(cdMuscle.equals("TA")){
            length =    1.5002 * StrictMath.pow(10, -10) * StrictMath.pow(ankleAngle, 4) + 
                        2.4220 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) - 
                        1.4106 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) - 
                        7.4414 * StrictMath.pow(10, -4) * ankleAngle + 
                        0.30587;
        }
    }

    /** Atualiza o braço de momento (m) para os ângulos do tornozelo (graus) e do joelho. */
    public void updateMomentArm(double ankleAngle, double kneeAngle) {
        polynomialMomentArm(ankleAngle, kneeAngle);
        if (momentArmScale != 1) {
            momentArm = momentArmScale * momentArm;
        }
    }

    private void polynomialMomentArm(double ankleAngle, double kneeAngle) {
        
        if(cdMuscle.equals("SOL")){

            momentArm =    -5.4944 * StrictMath.pow(10, -11) * StrictMath.pow(ankleAngle, 4) - 
                        2.2185 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) + 
                        5.4507 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                        2.5739 * StrictMath.pow(10, -4) * ankleAngle -
                        0.041363;
        }
        else if(cdMuscle.equals("MG")){
            if(kneeAngle == 0){
                momentArm =    -1.0214 * StrictMath.pow(10, -10) * StrictMath.pow(ankleAngle, 4) - 
                            1.8660 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) + 
                            6.0830 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                            1.3053 * StrictMath.pow(10, -4) * ankleAngle -
                            0.042864;

        }
        else if(kneeAngle == 90){
                momentArm =    -1.0296 * StrictMath.pow(10, -10) * StrictMath.pow(ankleAngle, 4) - 
                            1.8619 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) + 
                            6.0872 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                            1.2988 * StrictMath.pow(10, -4) * ankleAngle - 
                            0.042841;
        }
        else
                momentArm = 0;
        }
        else if(cdMuscle.equals("LG")){
            if(kneeAngle == 0){
                momentArm =    -1.0234 * StrictMath.pow(10, -10) * StrictMath.pow(ankleAngle, 4) - 
                            1.9345 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) + 
                            6.1803 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                            1.4388 * StrictMath.pow(10, -4) * ankleAngle - 
                            0.043687;
            }
            else if(kneeAngle == 90){
                momentArm = -1.0261 * StrictMath.pow(10, -10) * StrictMath.pow(ankleAngle, 4) - 
                            1.9351 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) + 
                            6.1825 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                            1.4374 * StrictMath.pow(10, -4) * ankleAngle - 
                            0.043684;
            }
            else
                momentArm = 0;
        }
        else if(cdMuscle.equals("TA")){
            momentArm =    -4.3391 * StrictMath.pow(10, -10) * StrictMath.pow(ankleAngle, 4) - 
                        4.4462 * StrictMath.pow(10, -8) * StrictMath.pow(ankleAngle, 3) - 
                        3.8880 * StrictMath.pow(10, -6) * StrictMath.pow(ankleAngle, 2) + 
                        1.6568 * StrictMath.pow(10, -4) * ankleAngle + 
                        0.042616;
        }
    }

    public String cdMuscle() {
        return cdMuscle;
    }

    public double length() {
        return length;
    }

    public double momentArm() {
        return momentArm;
    }
}
