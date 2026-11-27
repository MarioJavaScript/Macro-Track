package com.macrotrack.dao;

import com.macrotrack.db.Conexion;
import com.macrotrack.model.Alimento;
import com.macrotrack.model.IngredienteReceta;
import com.macrotrack.model.Macros;
import com.macrotrack.model.Receta;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a las tablas receta y receta_alimento mediante procedimientos almacenados.
 */
public class RecetaDAO {

    private static final String SP_INSERTAR = "{call sp_receta_insertar(?, ?, ?)}";
    private static final String SP_AGREGAR_ALIMENTO = "{call sp_receta_agregar_alimento(?, ?, ?)}";
    private static final String SP_LISTAR_POR_USUARIO = "{call sp_receta_listar_por_usuario(?)}";
    private static final String SP_BUSCAR_POR_ID = "{call sp_receta_buscar_por_id(?)}";
    private static final String SP_INGREDIENTES = "{call sp_receta_ingredientes(?)}";
    private static final String SP_ELIMINAR = "{call sp_receta_eliminar(?)}";

    /**
     * Guarda una receta y todos sus ingredientes en una sola transacción.
     * Usa: sp_receta_insertar y sp_receta_agregar_alimento
     */
    public int insertar(Receta receta) throws SQLException {
        try (Connection con = Conexion.obtener()) {
            con.setAutoCommit(false);
            try {
                int id;
                try (CallableStatement cs = con.prepareCall(SP_INSERTAR)) {
                    cs.setInt(1, receta.getUsuarioId());
                    cs.setString(2, receta.getNombre());
                    cs.registerOutParameter(3, Types.INTEGER);
                    cs.execute();
                    id = cs.getInt(3);
                }

                try (CallableStatement cs = con.prepareCall(SP_AGREGAR_ALIMENTO)) {
                    for (IngredienteReceta ing : receta.getIngredientes()) {
                        cs.setInt(1, id);
                        cs.setInt(2, ing.getAlimento().getId());
                        cs.setDouble(3, ing.getGramos());
                        cs.execute();
                    }
                }

                con.commit();
                return id;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    /**
     * Lista las recetas de un usuario, cada una con sus ingredientes.
     * Usa: sp_receta_listar_por_usuario y sp_receta_ingredientes
     */
    public List<Receta> listarPorUsuario(int usuarioId) throws SQLException {
        List<Receta> recetas = new ArrayList<>();
        try (Connection con = Conexion.obtener()) {
            try (CallableStatement cs = con.prepareCall(SP_LISTAR_POR_USUARIO)) {
                cs.setInt(1, usuarioId);
                try (ResultSet rs = cs.executeQuery()) {
                    while (rs.next()) {
                        recetas.add(mapearReceta(rs));
                    }
                }
            }
            for (Receta r : recetas) {
                r.setIngredientes(cargarIngredientes(con, r.getId()));
            }
        }
        return recetas;
    }

    /**
     * Busca una receta por id (con sus ingredientes); vacío si no existe.
     * Usa: sp_receta_buscar_por_id y sp_receta_ingredientes
     */
    public Optional<Receta> buscarPorId(int id) throws SQLException {
        try (Connection con = Conexion.obtener()) {
            Receta receta = null;
            try (CallableStatement cs = con.prepareCall(SP_BUSCAR_POR_ID)) {
                cs.setInt(1, id);
                try (ResultSet rs = cs.executeQuery()) {
                    if (rs.next()) {
                        receta = mapearReceta(rs);
                    }
                }
            }
            if (receta == null) {
                return Optional.empty();
            }
            receta.setIngredientes(cargarIngredientes(con, receta.getId()));
            return Optional.of(receta);
        }
    }

    /**
     * Elimina una receta y sus ingredientes (ON DELETE CASCADE).
     * Usa: sp_receta_eliminar
     */
    public void eliminar(int id) throws SQLException {
        try (Connection con = Conexion.obtener();
             CallableStatement cs = con.prepareCall(SP_ELIMINAR)) {
            cs.setInt(1, id);
            cs.execute();
        }
    }

    private List<IngredienteReceta> cargarIngredientes(Connection con, int recetaId) throws SQLException {
        List<IngredienteReceta> lista = new ArrayList<>();
        try (CallableStatement cs = con.prepareCall(SP_INGREDIENTES)) {
            cs.setInt(1, recetaId);
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    Alimento alimento = new Alimento();
                    alimento.setId(rs.getInt("alimento_id"));
                    alimento.setNombre(rs.getString("alimento_nombre"));
                    alimento.setPor100g(new Macros(
                            rs.getDouble("kcal_100g"),
                            rs.getDouble("proteina_100g"),
                            rs.getDouble("carbohidratos_100g"),
                            rs.getDouble("grasas_100g")));
                    alimento.setIdExterno(rs.getString("alimento_id_externo"));
                    alimento.setActivo(rs.getBoolean("alimento_activo"));

                    lista.add(new IngredienteReceta(alimento, rs.getDouble("gramos")));
                }
            }
        }
        return lista;
    }

    private Receta mapearReceta(ResultSet rs) throws SQLException {
        Receta r = new Receta();
        r.setId(rs.getInt("id"));
        r.setUsuarioId(rs.getInt("usuario_id"));
        r.setNombre(rs.getString("nombre"));
        return r;
    }
}
