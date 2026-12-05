package ch.so.agi.hop.vector.transforms;

import ch.so.agi.hop.vector.core.LayerSchema;
import ch.so.agi.hop.vector.core.VectorFormat;
import ch.so.agi.hop.vector.core.VectorProvider;
import java.util.List;
import org.apache.hop.core.util.Utils;
import org.apache.hop.core.variables.IVariables;
import org.apache.hop.pipeline.PipelineMeta;
import org.apache.hop.ui.core.PropsUi;
import org.apache.hop.ui.core.dialog.BaseDialog;
import org.apache.hop.ui.core.widget.ComboVar;
import org.apache.hop.ui.core.widget.TextVar;
import org.apache.hop.ui.pipeline.transform.BaseTransformDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FormAttachment;
import org.eclipse.swt.layout.FormData;
import org.eclipse.swt.layout.FormLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

public class VectorReaderDialog extends BaseTransformDialog {

  @FunctionalInterface
  interface DirectoryPicker {
    String open(Shell parent, String initialPath);
  }

  private final VectorReaderMeta input;
  private final DirectoryPicker directoryPicker;
  private TextVar wFileName, wCharset, wTimezone, wCrs;
  private org.eclipse.swt.widgets.Combo wFormat;
  private GeoJsonFormatControls geoJsonOptions;
  private Button wbFile;
  private ComboVar wLayerName;
  private Text wAvailableFieldsPreview;
  private TextVar wGeometryFieldName;
  private VectorReaderDialogComposite content;
  private List<LayerSchema> layerDefinitions = List.of();
  private boolean suppressSchemaRefresh;
  private boolean geometryFieldAutoPopulated;

  public VectorReaderDialog(
      Shell parent,
      IVariables variables,
      VectorReaderMeta transformMeta,
      PipelineMeta pipelineMeta) {
    this(
        parent,
        variables,
        transformMeta,
        pipelineMeta,
        VectorReaderDialog::openNativeDirectoryDialog);
  }

  VectorReaderDialog(
      Shell parent,
      IVariables variables,
      VectorReaderMeta transformMeta,
      PipelineMeta pipelineMeta,
      DirectoryPicker directoryPicker) {
    super(parent, variables, transformMeta, pipelineMeta);
    this.input = transformMeta;
    this.directoryPicker = directoryPicker;
  }

  @Override
  public String open() {
    shell = new Shell(getParent(), SWT.DIALOG_TRIM | SWT.RESIZE | SWT.MIN | SWT.MAX);
    PropsUi.setLook(shell);
    setShellImage(shell, input);
    shell.setText("Vector Reader");
    shell.setMinimumSize(800, 560);

    changed = input.hasChanged();
    FormLayout layout = new FormLayout();
    layout.marginWidth = PropsUi.getFormMargin();
    layout.marginHeight = PropsUi.getFormMargin();
    shell.setLayout(layout);
    int margin = PropsUi.getMargin();

    wlTransformName = new Label(shell, SWT.RIGHT);
    wlTransformName.setText("Transform name");
    PropsUi.setLook(wlTransformName);
    fdlTransformName = new FormData();
    fdlTransformName.left = new FormAttachment(0, 0);
    fdlTransformName.right = new FormAttachment(props.getMiddlePct(), -margin);
    fdlTransformName.top = new FormAttachment(0, margin);
    wlTransformName.setLayoutData(fdlTransformName);

    wTransformName = new Text(shell, SWT.SINGLE | SWT.LEFT | SWT.BORDER);
    wTransformName.setText(transformName);
    PropsUi.setLook(wTransformName);
    fdTransformName = new FormData();
    fdTransformName.left = new FormAttachment(props.getMiddlePct(), 0);
    fdTransformName.right = new FormAttachment(100, 0);
    fdTransformName.top = new FormAttachment(0, margin);
    wTransformName.setLayoutData(fdTransformName);

    Label formatLabel = new Label(shell, SWT.RIGHT);
    formatLabel.setText("Format");
    FormData fl = new FormData();
    fl.left = new FormAttachment(0, 0);
    fl.right = new FormAttachment(props.getMiddlePct(), -margin);
    fl.top = new FormAttachment(wTransformName, margin);
    formatLabel.setLayoutData(fl);
    wFormat = new org.eclipse.swt.widgets.Combo(shell, SWT.READ_ONLY);
    wFormat.setItems(
        new String[] {"AUTO", "SHAPEFILE", "GEOPACKAGE", "FILEGEODATABASE", "GEOJSON"});
    FormData ff = new FormData();
    ff.left = new FormAttachment(props.getMiddlePct(), 0);
    ff.right = new FormAttachment(100, 0);
    ff.top = new FormAttachment(wTransformName, margin);
    wFormat.setLayoutData(ff);
    wFormat.setText(input.getFormat());
    geoJsonOptions = new GeoJsonFormatControls(shell, variables);
    geoJsonOptions.load(input);
    FormData jsonData = new FormData();
    jsonData.left = new FormAttachment(0, 0);
    jsonData.right = new FormAttachment(100, 0);
    jsonData.top = new FormAttachment(wFormat, margin);
    geoJsonOptions.setLayoutData(jsonData);
    Button wOk = new Button(shell, SWT.PUSH);
    wOk.setText("OK");
    Button wCancel = new Button(shell, SWT.PUSH);
    wCancel.setText("Cancel");
    setButtonPositions(new Button[] {wOk, wCancel}, margin, null);

    FormData fdMain = new FormData();
    fdMain.left = new FormAttachment(0, 0);
    fdMain.top = new FormAttachment(geoJsonOptions, margin);
    fdMain.right = new FormAttachment(100, 0);
    fdMain.bottom = new FormAttachment(wOk, -margin * 2);

    content = new VectorReaderDialogComposite(shell, SWT.NONE, variables, props.getMiddlePct());
    content.setLayoutData(fdMain);

    wCharset = content.getCharset();
    wTimezone = content.getTimezone();
    wCrs = content.getCrs();
    wFileName = content.getFileName();
    wbFile = content.getBrowseFileButton();
    wLayerName = content.getLayerName();
    wAvailableFieldsPreview = content.getAvailableFieldsPreview();
    wGeometryFieldName = content.getGeometryFieldName();

    wTransformName.addModifyListener(e -> input.setChanged());
    wFileName.addModifyListener(
        e -> {
          input.setChanged();
          if (!suppressSchemaRefresh) {
            loadLayersAndPreview();
          }
        });
    wLayerName.addModifyListener(
        e -> {
          input.setChanged();
          if (!suppressSchemaRefresh) {
            refreshFieldsPreview();
          }
        });
    wGeometryFieldName.addModifyListener(
        e -> {
          input.setChanged();
          if (!suppressSchemaRefresh) geometryFieldAutoPopulated = false;
        });
    wbFile.addListener(SWT.Selection, e -> browse());
    wOk.addListener(SWT.Selection, e -> ok());
    wCancel.addListener(SWT.Selection, e -> cancel());

    wFormat.addListener(
        SWT.Selection,
        e -> {
          input.setChanged();
          updateBrowseButton();
          loadLayersAndPreview();
        });
    for (var option : new TextVar[] {wCharset, wTimezone, wCrs})
      option.addModifyListener(
          e -> {
            if (!suppressSchemaRefresh) loadLayersAndPreview();
          });
    geoJsonOptions.onChange(
        () -> {
          input.setChanged();
          if (!suppressSchemaRefresh) loadLayersAndPreview();
        });
    getData();
    updateBrowseButton();
    loadLayersAndPreview();
    input.setChanged(changed);
    BaseDialog.defaultShellHandling(shell, c -> ok(), c -> cancel());
    return transformName;
  }

  private void browse() {
    if (usesDirectoryBrowser(wFormat.getText())) {
      String initialPath = resolveUiValue(wFileName.getText());
      if (initialPath.contains("${")) initialPath = "";
      String selected = directoryPicker.open(shell, initialPath);
      if (selected != null) wFileName.setText(selected);
      return;
    }
    FileDialog dialog = new FileDialog(shell, SWT.OPEN);
    dialog.setFilterExtensions(new String[] {"*.shp;*.gpkg;*.geojson;*.json", "*.*"});
    dialog.setFilterNames(new String[] {"Vector files", "All files"});
    String current = wFileName.getText();
    if (!Utils.isEmpty(current)) {
      dialog.setFilterPath(current);
    }
    String selected = dialog.open();
    if (selected != null) {
      wFileName.setText(selected);
    }
  }

  private static String openNativeDirectoryDialog(Shell parent, String initialPath) {
    DirectoryDialog dialog = new DirectoryDialog(parent);
    if (!Utils.isEmpty(initialPath)) dialog.setFilterPath(initialPath);
    return dialog.open();
  }

  static boolean usesDirectoryBrowser(String format) {
    return "FILEGEODATABASE".equalsIgnoreCase(format);
  }

  static String browseButtonLabel(String format) {
    return usesDirectoryBrowser(format) ? "Browse folder..." : "Browse...";
  }

  private void updateBrowseButton() {
    if (wbFile != null && !wbFile.isDisposed()) {
      wbFile.setText(browseButtonLabel(wFormat.getText()));
      content.layout(true, true);
    }
  }

  private void getData() {
    suppressSchemaRefresh = true;
    try {
      wCharset.setText(input.getCharset());
      wTimezone.setText(input.getTimezone());
      wCrs.setText(input.getCrsOverride());
      wFileName.setText(Utils.isEmpty(input.getFileName()) ? "" : input.getFileName());
      wLayerName.setText(Utils.isEmpty(input.getLayerName()) ? "" : input.getLayerName());
      wGeometryFieldName.setText(
          Utils.isEmpty(input.getGeometryFieldName()) ? "" : input.getGeometryFieldName());
      geometryFieldAutoPopulated = Utils.isEmpty(input.getGeometryFieldName());
      resetAvailableFieldsPreview("Select a vector file to inspect its schema.");
    } finally {
      suppressSchemaRefresh = false;
    }
    wTransformName.selectAll();
    wTransformName.setFocus();
  }

  private void loadLayersAndPreview() {
    boolean shp =
        wFormat.getText().equals("SHAPEFILE")
            || wFormat.getText().equals("AUTO")
                && wFileName.getText().toLowerCase(java.util.Locale.ROOT).endsWith(".shp");
    wCharset.setEnabled(shp);
    wTimezone.setEnabled(shp);
    String resolvedFileName = resolveUiValue(wFileName.getText());
    boolean json =
        wFormat.getText().equals("GEOJSON")
            || wFormat.getText().equals("AUTO")
                && (resolvedFileName.toLowerCase(java.util.Locale.ROOT).endsWith(".json")
                    || resolvedFileName.toLowerCase(java.util.Locale.ROOT).endsWith(".geojson"));
    geoJsonOptions.setVisible(json);
    ((FormData) geoJsonOptions.getLayoutData()).height = json ? SWT.DEFAULT : 0;
    wCrs.setEnabled(!json);
    wLayerName.setEnabled(!json);
    shell.layout(true, true);
    if (resolvedFileName.isBlank()) {
      layerDefinitions = List.of();
      clearLayerCombo();
      clearAutoPopulatedGeometryField();
      resetAvailableFieldsPreview("Select a vector file to inspect its schema.");
      return;
    }
    if (resolvedFileName.contains("${")) {
      layerDefinitions = List.of();
      clearLayerCombo();
      clearAutoPopulatedGeometryField();
      resetAvailableFieldsPreview(
          "Schema preview unavailable because the file name contains unresolved variables.");
      return;
    }

    try {
      var request = draft().request(variables, ch.so.agi.hop.vector.core.Diagnostics.NONE);
      layerDefinitions = VectorProviders.get(VectorFormat.resolve(wFormat.getText(), request.file()))
          .layers(request);
      populateLayerCombo(layerDefinitions);
      refreshFieldsPreview();
    } catch (Throwable e) {
      // Schema inspection is optional design-time assistance. A broken third-party SPI or native
      // service must never make the whole transform dialog impossible to open.
      layerDefinitions = List.of();
      clearLayerCombo();
      clearAutoPopulatedGeometryField();
      resetAvailableFieldsPreview("No schema information available.\n" + rootCauseMessage(e));
    }
  }

  private void populateLayerCombo(List<LayerSchema> layers) {
    String currentLayer = resolveUiValue(wLayerName.getText());
    suppressSchemaRefresh = true;
    try {
      wLayerName.removeAll();
      for (LayerSchema layer : layers) {
        wLayerName.add(layer.name());
      }

      if (layers.isEmpty()) {
        wLayerName.setText("");
        return;
      }

      try {
        wLayerName.setText(VectorProvider.resolveLayer(layers, currentLayer).name());
      } catch (IllegalArgumentException e) {
        wLayerName.setText(layers.get(0).name());
      }
    } finally {
      suppressSchemaRefresh = false;
    }
  }

  private void clearLayerCombo() {
    suppressSchemaRefresh = true;
    try {
      wLayerName.removeAll();
      wLayerName.setText("");
    } finally {
      suppressSchemaRefresh = false;
    }
  }

  private void refreshFieldsPreview() {
    if (layerDefinitions.isEmpty()) {
      resetAvailableFieldsPreview("Vector dataset contains no layers.");
      return;
    }

    try {
      LayerSchema layer =
          VectorProvider.resolveLayer(layerDefinitions, resolveUiValue(wLayerName.getText()));
      if (!layer.name().equals(wLayerName.getText())) {
        suppressSchemaRefresh = true;
        try {
          wLayerName.setText(layer.name());
        } finally {
          suppressSchemaRefresh = false;
        }
      }
      updateGeometryFieldDefault(layer.geometryColumn());
      String preview = formatFieldPreview(layer);
      var path = java.nio.file.Path.of(variables.resolve(wFileName.getText()));
      if (ch.so.agi.hop.vector.core.VectorFormat.resolve(wFormat.getText(), path)
          == ch.so.agi.hop.vector.core.VectorFormat.FILEGEODATABASE)
        preview += ch.so.agi.hop.vector.formats.filegeodatabase.FileGdbCatalog.preview(path);
      wAvailableFieldsPreview.setText(preview);
    } catch (Exception e) {
      resetAvailableFieldsPreview(e.getMessage());
    }
  }

  static String formatFieldPreview(LayerSchema layer) {
    StringBuilder preview = new StringBuilder();
    preview.append("Layer: ").append(layer.name()).append('\n');
    preview
        .append("Geometry type: ")
        .append(layer.geometryType().isBlank() ? "(none)" : layer.geometryType())
        .append('\n');
    preview
        .append("Geometry field: ")
        .append(layer.geometryColumn().isBlank() ? "(none)" : layer.geometryColumn())
        .append('\n');
    preview
        .append("Dimension: ")
        .append(layer.geometry() == null ? "" : layer.geometry().dimension())
        .append("\nCRS: ")
        .append(layer.srid())
        .append("\n");
    if (layer.xyPrecision() != null) {
      var p = layer.xyPrecision();
      preview
          .append("XY resolution: ")
          .append(p.resolution())
          .append("\nXY tolerance: ")
          .append(p.tolerance())
          .append("\nXY origin: ")
          .append(p.xOrigin())
          .append(", ")
          .append(p.yOrigin())
          .append('\n');
    }
    preview.append("Fields:");
    var fields = layer.rowMeta().getValueMetaList().stream()
        .filter(field -> !field.getName().equals(layer.geometryColumn()))
        .toList();
    if (fields.isEmpty()) {
      preview.append("\n- (none)");
    } else {
      for (var field : fields) {
        preview
            .append("\n- ")
            .append(field.getName())
            .append(" (")
            .append(displayType(field.getType()))
            .append(')')
            .append(" length=")
            .append(field.getLength())
            .append(" precision=")
            .append(field.getPrecision());
      }
    }
    return preview.toString();
  }

  private static String displayType(int type) {
    return switch (type) {
      case org.apache.hop.core.row.IValueMeta.TYPE_INTEGER -> "INTEGER";
      case org.apache.hop.core.row.IValueMeta.TYPE_NUMBER -> "NUMBER";
      case org.apache.hop.core.row.IValueMeta.TYPE_BIGNUMBER -> "BIGNUMBER";
      case org.apache.hop.core.row.IValueMeta.TYPE_BOOLEAN -> "BOOLEAN";
      case org.apache.hop.core.row.IValueMeta.TYPE_DATE -> "DATE";
      case org.apache.hop.core.row.IValueMeta.TYPE_BINARY -> "BINARY";
      case org.apache.hop.core.row.IValueMeta.TYPE_TIMESTAMP -> "TIMESTAMP";
      default -> "STRING";
    };
  }

  private void resetAvailableFieldsPreview(String message) {
    if (wAvailableFieldsPreview != null && !wAvailableFieldsPreview.isDisposed()) {
      wAvailableFieldsPreview.setText(message == null ? "" : message);
    }
  }

  private void updateGeometryFieldDefault(String sourceGeometryField) {
    if (!geometryFieldAutoPopulated) return;
    suppressSchemaRefresh = true;
    try {
      wGeometryFieldName.setText(sourceGeometryField == null ? "" : sourceGeometryField);
      geometryFieldAutoPopulated = true;
    } finally {
      suppressSchemaRefresh = false;
    }
  }

  private void clearAutoPopulatedGeometryField() {
    if (!geometryFieldAutoPopulated) return;
    suppressSchemaRefresh = true;
    try {
      wGeometryFieldName.setText("");
    } finally {
      suppressSchemaRefresh = false;
    }
  }

  private static String rootCauseMessage(Throwable throwable) {
    Throwable current = throwable;
    while (current.getCause() != null && current.getCause() != current) {
      current = current.getCause();
    }
    String message = current.getMessage();
    if (!Utils.isEmpty(message)) {
      return message;
    }
    return current.getClass().getSimpleName();
  }

  private String resolveUiValue(String value) {
    if (value == null) {
      return "";
    }
    return variables == null ? value.trim() : variables.resolve(value).trim();
  }

  private void ok() {
    if (Utils.isEmpty(wTransformName.getText())) {
      return;
    }
    transformName = wTransformName.getText();
    geoJsonOptions.save(input);
    input.setCharset(wCharset.getText());
    input.setTimezone(wTimezone.getText());
    input.setCrsOverride(wCrs.getText());
    input.setFileName(wFileName.getText());
    input.setFormat(wFormat.getText());
    input.setLayerName(wLayerName.getText());
    input.setGeometryFieldName(wGeometryFieldName.getText());
    input.setChanged();
    dispose();
  }

  private VectorReaderMeta draft() {
    var m = new VectorReaderMeta();
    geoJsonOptions.save(m);
    m.setFileName(wFileName.getText());
    m.setFormat(wFormat.getText());
    m.setLayerName("");
    m.setGeometryFieldName("");
    m.setCharset(wCharset.getText());
    m.setTimezone(wTimezone.getText());
    m.setCrsOverride(wCrs.getText());
    return m;
  }

  private void cancel() {
    transformName = null;
    input.setChanged(changed);
    dispose();
  }
}
