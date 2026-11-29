package com.macrotrack.service;

import com.macrotrack.dao.AlimentoDAO;
import com.macrotrack.dao.RecetaDAO;
import com.macrotrack.dao.RegistroDAO;
import com.macrotrack.model.Alimento;
import com.macrotrack.model.IngredienteReceta;
import com.macrotrack.model.Receta;
import com.macrotrack.model.Registro;
import com.macrotrack.model.TipoComida;
import com.macrotrack.util.Sesion;
import com.macrotrack.util.Validar;
import com.macrotrack.util.excepciones.AccesoDenegadoException;
import com.macrotrack.util.excepciones.ErrorBDException;
import com.macrotrack.util.excepciones.NoEncontradoException;
import com.macrotrack.util.excepciones.ValidacionException;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Gestión de recetas guardadas (comidas frecuentes) del usuario en sesión.
 */
public class RecetaService {

    private static final int MAX_NOMBRE = 80;
    private static final double MIN_GRAMOS = 0.1;
    private static final double MAX_GRAMOS = 5000;
    private static final String SQLSTATE_DUPLICADO = "23000";

    private final RecetaDAO recetaDAO;
    private final AlimentoDAO alimentoDAO;
    private final RegistroDAO registroDAO;

    public RecetaService() {
        this.recetaDAO = new RecetaDAO();
        this.alimentoDAO = new AlimentoDAO();
        this.registroDAO = new RegistroDAO();
    }

    /** Devuelve todas las recetas del usuario en sesión (con sus ingredientes). */
    public List<Receta> listar() {
        int usuarioId = Sesion.actual().getId();
        try {
            return recetaDAO.listarPorUsuario(usuarioId);
        } catch (SQLException e) {
            throw new ErrorBDException(e);
        }
    }

    /**
     * Crea una receta nueva para el usuario en sesión.
     *
     * @return la receta guardada, con su id
     */
    public Receta crear(String nombre, List<IngredienteReceta> ingredientes) {
        int usuarioId = Sesion.actual().getId();
        String nombreLimpio = Validar.texto(nombre, "El nombre", MAX_NOMBRE);
        if (ingredientes == null || ingredientes.isEmpty()) {
            throw new ValidacionException("Agrega al menos un ingrediente a la receta");
        }

        try {
            List<IngredienteReceta> validados = new ArrayList<>();
            Set<Integer> alimentosUsados = new HashSet<>();

            for (IngredienteReceta ing : ingredientes) {
                if (ing == null || ing.getAlimento() == null) {
                    throw new ValidacionException("Todos los ingredientes deben tener un alimento válido");
                }
                double gramos = RegistroService.redondearGramos(ing.getGramos());
                Validar.rango(gramos, MIN_GRAMOS, MAX_GRAMOS, "Los gramos");

                int alimentoId = ing.getAlimento().getId();
                if (!alimentosUsados.add(alimentoId)) {
                    throw new ValidacionException("No puedes repetir el mismo alimento en una receta");
                }

                Alimento alimento = alimentoDAO.buscarPorId(alimentoId)
                        .orElseThrow(() -> new NoEncontradoException("Uno de los alimentos no existe"));
                if (!alimento.isActivo()) {
                    throw new ValidacionException("El alimento \"" + alimento.getNombre() + "\" ya no está disponible");
                }
                validados.add(new IngredienteReceta(alimento, gramos));
            }

            Receta receta = new Receta(usuarioId, nombreLimpio, validados);
            receta.setId(recetaDAO.insertar(receta));
            return receta;
        } catch (SQLException e) {
            if (SQLSTATE_DUPLICADO.equals(e.getSQLState())) {
                throw new ValidacionException("Ya tienes una receta con ese nombre");
            }
            throw new ErrorBDException(e);
        }
    }

    /** Elimina una receta propia del usuario en sesión. */
    public void eliminar(int recetaId) {
        try {
            buscarPropia(recetaId);
            recetaDAO.eliminar(recetaId);
        } catch (SQLException e) {
            throw new ErrorBDException(e);
        }
    }

    /**
     * Registra todos los ingredientes de una receta propia en la fecha y tipo de comida indicados.
     *
     * @return los registros creados en el día
     */
    public List<Registro> registrarEnDia(int recetaId, TipoComida tipo, LocalDate fecha) {
        int usuarioId = Sesion.actual().getId();
        if (tipo == null) {
            throw new ValidacionException("Elige el tipo de comida");
        }
        if (fecha == null) {
            throw new ValidacionException("Elige una fecha");
        }

        try {
            Receta receta = buscarPropia(recetaId);
            if (receta.getIngredientes().isEmpty()) {
                throw new ValidacionException("La receta no tiene ingredientes");
            }

            // Verificar primero que todos los ingredientes sigan activos antes de insertar
            for (IngredienteReceta ing : receta.getIngredientes()) {
                if (!ing.getAlimento().isActivo()) {
                    throw new ValidacionException(
                            "El alimento \"" + ing.getAlimento().getNombre() + "\" ya no está disponible");
                }
            }

            List<Registro> creados = new ArrayList<>();
            for (IngredienteReceta ing : receta.getIngredientes()) {
                Registro registro = new Registro(usuarioId, ing.getAlimento(), fecha, tipo, ing.getGramos());
                registro.setId(registroDAO.insertar(registro));
                creados.add(registro);
            }
            return creados;
        } catch (SQLException e) {
            throw new ErrorBDException(e);
        }
    }

    private Receta buscarPropia(int recetaId) throws SQLException {
        int usuarioId = Sesion.actual().getId();
        Receta receta = recetaDAO.buscarPorId(recetaId)
                .orElseThrow(() -> new NoEncontradoException("La receta no existe"));
        if (receta.getUsuarioId() != usuarioId) {
            throw new AccesoDenegadoException("Esa receta no te pertenece");
        }
        return receta;
    }
}
