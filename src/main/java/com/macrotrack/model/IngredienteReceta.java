package com.macrotrack.model;

/**
 * Un alimento con su cantidad en gramos dentro de una receta (tabla receta_alimento).
 */
public class IngredienteReceta {

    private Alimento alimento;
    private double gramos;

    public IngredienteReceta() {
    }

    public IngredienteReceta(Alimento alimento, double gramos) {
        this.alimento = alimento;
        this.gramos = gramos;
    }

    /** Calcula los macros que aporta este ingrediente según sus gramos. */
    public Macros getMacros() {
        if (alimento == null || gramos <= 0) {
            return Macros.CERO;
        }
        return alimento.calcularPara(gramos);
    }

    public Alimento getAlimento() {
        return alimento;
    }

    public void setAlimento(Alimento alimento) {
        this.alimento = alimento;
    }

    public double getGramos() {
        return gramos;
    }

    public void setGramos(double gramos) {
        this.gramos = gramos;
    }
}
