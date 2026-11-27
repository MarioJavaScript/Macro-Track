package com.macrotrack.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Comida frecuente o receta guardada por un usuario (tabla receta).
 */
public class Receta {

    private int id;
    private int usuarioId;
    private String nombre;
    private List<IngredienteReceta> ingredientes = new ArrayList<>();

    public Receta() {
    }

    public Receta(int usuarioId, String nombre, List<IngredienteReceta> ingredientes) {
        this.usuarioId = usuarioId;
        this.nombre = nombre;
        if (ingredientes != null) {
            this.ingredientes = new ArrayList<>(ingredientes);
        }
    }

    /** Suma los macros de todos los ingredientes de la receta. */
    public Macros getMacrosTotales() {
        Macros total = Macros.CERO;
        for (IngredienteReceta ing : ingredientes) {
            total = total.sumar(ing.getMacros());
        }
        return total;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(int usuarioId) {
        this.usuarioId = usuarioId;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public List<IngredienteReceta> getIngredientes() {
        return ingredientes;
    }

    public void setIngredientes(List<IngredienteReceta> ingredientes) {
        this.ingredientes = ingredientes != null ? new ArrayList<>(ingredientes) : new ArrayList<>();
    }

    @Override
    public String toString() {
        return nombre;
    }
}
