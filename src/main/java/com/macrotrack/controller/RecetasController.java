package com.macrotrack.controller;

import com.macrotrack.model.Alimento;
import com.macrotrack.model.IngredienteReceta;
import com.macrotrack.model.Macros;
import com.macrotrack.model.Receta;
import com.macrotrack.model.TipoComida;
import com.macrotrack.service.AlimentoService;
import com.macrotrack.service.RecetaService;
import com.macrotrack.service.RegistroService;
import com.macrotrack.util.Validar;
import com.macrotrack.util.excepciones.MacroTrackException;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static com.macrotrack.controller.DashboardController.formato;

/**
 * Pantalla para gestionar recetas guardadas (comidas frecuentes) y registrarlas en un día.
 * Usa RecetaService y AlimentoService.
 */
public class RecetasController {

    @FXML private ListView<Receta> lstRecetas;
    @FXML private Label lblDetalleTitulo;
    @FXML private Label lblDetalleMacros;
    @FXML private ListView<IngredienteReceta> lstDetalleIngredientes;
    @FXML private ComboBox<TipoComida> cmbTipo;
    @FXML private DatePicker dpFecha;
    @FXML private Button btnRegistrar;
    @FXML private Button btnEliminar;

    @FXML private TextField txtNombreReceta;
    @FXML private TextField txtBuscarAlimento;
    @FXML private ListView<Alimento> lstCatalogo;
    @FXML private TextField txtGramos;
    @FXML private ListView<IngredienteReceta> lstNuevosIngredientes;
    @FXML private Button btnQuitarIngrediente;
    @FXML private Label lblTotalNueva;
    @FXML private Button btnGuardarReceta;

    private final RecetaService recetaService = new RecetaService();
    private final AlimentoService alimentoService = new AlimentoService();

    private List<Alimento> catalogo = new ArrayList<>();

    @FXML
    private void initialize() {
        cmbTipo.getItems().setAll(TipoComida.values());
        cmbTipo.setValue(tipoSegunHora());
        dpFecha.setValue(LocalDate.now());

        lstRecetas.setCellFactory(lista -> new CeldaReceta());
        lstRecetas.setPlaceholder(new Label("Aún no tienes recetas guardadas"));
        lstDetalleIngredientes.setCellFactory(lista -> new CeldaIngrediente());
        lstDetalleIngredientes.setPlaceholder(new Label("Sin ingredientes para mostrar"));
        lstNuevosIngredientes.setCellFactory(lista -> new CeldaIngrediente());
        lstNuevosIngredientes.setPlaceholder(new Label("Agrega alimentos del catálogo"));
        lstCatalogo.setPlaceholder(new Label("No hay alimentos disponibles"));

        lstRecetas.getSelectionModel().selectedItemProperty()
                .addListener((obs, anterior, nueva) -> mostrarDetalle(nueva));
        lstRecetas.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DELETE || e.getCode() == KeyCode.BACK_SPACE) {
                eliminarReceta();
            }
        });

        lstCatalogo.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && e.getButton() == MouseButton.PRIMARY) {
                txtGramos.requestFocus();
            }
        });
        txtBuscarAlimento.textProperty().addListener((obs, anterior, texto) -> filtrarCatalogo(texto));

        lstNuevosIngredientes.getSelectionModel().selectedItemProperty()
                .addListener((obs, anterior, sel) -> btnQuitarIngrediente.setDisable(sel == null));
        lstNuevosIngredientes.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DELETE || e.getCode() == KeyCode.BACK_SPACE) {
                quitarIngrediente();
            }
        });

        btnQuitarIngrediente.setDisable(true);
        mostrarDetalle(null);
        actualizarTotalNueva();

        cargarCatalogo();
        cargarRecetas();
    }

    /** El dashboard le pasa la fecha que estaba viendo. */
    public void setFecha(LocalDate fecha) {
        if (fecha != null) {
            dpFecha.setValue(fecha);
        }
    }

    private void cargarCatalogo() {
        try {
            catalogo = alimentoService.listarTodos();
            lstCatalogo.getItems().setAll(catalogo);
        } catch (MacroTrackException e) {
            Navegacion.error(e.getMessage());
        }
    }

    private void filtrarCatalogo(String texto) {
        String limpio = texto == null ? "" : texto.trim();
        if (limpio.isEmpty()) {
            lstCatalogo.getItems().setAll(catalogo);
        } else {
            lstCatalogo.getItems().setAll(RegistrarComidaController.filtrar(catalogo, limpio));
        }
    }

    private void cargarRecetas() {
        try {
            lstRecetas.getItems().setAll(recetaService.listar());
            if (!lstRecetas.getItems().isEmpty()) {
                lstRecetas.getSelectionModel().selectFirst();
            } else {
                mostrarDetalle(null);
            }
        } catch (MacroTrackException e) {
            Navegacion.error(e.getMessage());
        }
    }

    private void mostrarDetalle(Receta receta) {
        if (receta == null) {
            lblDetalleTitulo.setText("Selecciona una receta");
            lblDetalleMacros.setText("Elige una de la lista para ver sus ingredientes");
            lstDetalleIngredientes.getItems().clear();
            btnRegistrar.setDisable(true);
            btnEliminar.setDisable(true);
            return;
        }
        lblDetalleTitulo.setText(receta.getNombre());
        lblDetalleMacros.setText(resumenMacros(receta.getMacrosTotales()));
        lstDetalleIngredientes.getItems().setAll(receta.getIngredientes());
        btnRegistrar.setDisable(false);
        btnEliminar.setDisable(false);
    }

    // ---------------------------------------------------------------- acciones sobre receta seleccionada

    @FXML
    private void registrarReceta() {
        Receta receta = lstRecetas.getSelectionModel().getSelectedItem();
        if (receta == null) {
            return;
        }
        try {
            recetaService.registrarEnDia(receta.getId(), cmbTipo.getValue(), dpFecha.getValue());
            Navegacion.info("Se registró \"" + receta.getNombre() + "\" en tu día");

            DashboardController dashboard = Navegacion.ir(Navegacion.DASHBOARD);
            if (dashboard != null) {
                dashboard.setFecha(dpFecha.getValue());
            }
        } catch (MacroTrackException e) {
            Navegacion.error(e.getMessage());
        }
    }

    @FXML
    private void eliminarReceta() {
        Receta receta = lstRecetas.getSelectionModel().getSelectedItem();
        if (receta == null) {
            return;
        }
        if (!Navegacion.confirmar("¿Eliminar la receta \"" + receta.getNombre() + "\"?")) {
            return;
        }
        try {
            recetaService.eliminar(receta.getId());
            cargarRecetas();
        } catch (MacroTrackException e) {
            Navegacion.error(e.getMessage());
        }
    }

    // ---------------------------------------------------------------- formulario de nueva receta

    @FXML
    private void agregarIngrediente() {
        Alimento alimento = lstCatalogo.getSelectionModel().getSelectedItem();
        if (alimento == null) {
            Navegacion.error("Selecciona un alimento del catálogo");
            return;
        }
        for (IngredienteReceta existente : lstNuevosIngredientes.getItems()) {
            if (existente.getAlimento().getId() == alimento.getId()) {
                Navegacion.error("Ese alimento ya está en la receta");
                return;
            }
        }
        try {
            double gramos = RegistroService.redondearGramos(Navegacion.numero(txtGramos.getText(), "Los gramos"));
            Validar.rango(gramos, 0.1, 5000, "Los gramos");
            lstNuevosIngredientes.getItems().add(new IngredienteReceta(alimento, gramos));
            txtGramos.clear();
            actualizarTotalNueva();
        } catch (MacroTrackException e) {
            Navegacion.error(e.getMessage());
        }
    }

    @FXML
    private void quitarIngrediente() {
        IngredienteReceta seleccionado = lstNuevosIngredientes.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            return;
        }
        lstNuevosIngredientes.getItems().remove(seleccionado);
        actualizarTotalNueva();
    }

    @FXML
    private void guardarReceta() {
        try {
            Receta creada = recetaService.crear(
                    txtNombreReceta.getText(),
                    new ArrayList<>(lstNuevosIngredientes.getItems()));
            Navegacion.info("Se guardó la receta \"" + creada.getNombre() + "\"");
            limpiarFormulario();
            cargarRecetas();
            seleccionarRecetaPorId(creada.getId());
        } catch (MacroTrackException e) {
            Navegacion.error(e.getMessage());
        }
    }

    @FXML
    private void limpiarFormulario() {
        txtNombreReceta.clear();
        txtBuscarAlimento.clear();
        txtGramos.clear();
        lstNuevosIngredientes.getItems().clear();
        actualizarTotalNueva();
        txtNombreReceta.requestFocus();
    }

    private void seleccionarRecetaPorId(int id) {
        for (Receta r : lstRecetas.getItems()) {
            if (r.getId() == id) {
                lstRecetas.getSelectionModel().select(r);
                break;
            }
        }
    }

    private void actualizarTotalNueva() {
        Macros total = Macros.CERO;
        for (IngredienteReceta ing : lstNuevosIngredientes.getItems()) {
            total = total.sumar(ing.getMacros());
        }
        lblTotalNueva.setText("Total: " + resumenMacros(total));
        btnGuardarReceta.setDisable(lstNuevosIngredientes.getItems().isEmpty());
    }

    @FXML
    private void volver() {
        DashboardController dashboard = Navegacion.ir(Navegacion.DASHBOARD);
        if (dashboard != null) {
            dashboard.setFecha(dpFecha.getValue());
        }
    }

    private static String resumenMacros(Macros m) {
        return formato(m.getKcal()) + " kcal | P " + formato(m.getProteina())
                + " g | C " + formato(m.getCarbohidratos())
                + " g | G " + formato(m.getGrasas()) + " g";
    }

    private static TipoComida tipoSegunHora() {
        int hora = LocalTime.now().getHour();
        if (hora < 11) {
            return TipoComida.DESAYUNO;
        } else if (hora < 17) {
            return TipoComida.COMIDA;
        } else if (hora < 22) {
            return TipoComida.CENA;
        }
        return TipoComida.SNACK;
    }

    private static class CeldaReceta extends ListCell<Receta> {
        @Override
        protected void updateItem(Receta r, boolean vacia) {
            super.updateItem(r, vacia);
            if (vacia || r == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            int n = r.getIngredientes().size();
            String textoIng = n == 1 ? "1 ingrediente" : n + " ingredientes";
            Label titulo = new Label(r.getNombre() + "  ·  " + textoIng);
            titulo.setStyle("-fx-font-weight: bold;");
            Label detalle = new Label(resumenMacros(r.getMacrosTotales()));
            detalle.getStyleClass().add("texto-suave");
            setText(null);
            setGraphic(new VBox(2, titulo, detalle));
        }
    }

    private static class CeldaIngrediente extends ListCell<IngredienteReceta> {
        @Override
        protected void updateItem(IngredienteReceta ing, boolean vacia) {
            super.updateItem(ing, vacia);
            if (vacia || ing == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            Macros m = ing.getMacros();
            Label titulo = new Label(ing.getAlimento().getNombre() + "  ·  " + formato(ing.getGramos()) + " g");
            titulo.setStyle("-fx-font-weight: bold;");
            Label detalle = new Label(resumenMacros(m));
            detalle.getStyleClass().add("texto-suave");
            setText(null);
            setGraphic(new VBox(2, titulo, detalle));
        }
    }
}
