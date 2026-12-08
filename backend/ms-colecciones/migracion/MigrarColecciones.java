import java.nio.file.*;
import java.sql.*;
import java.util.Objects;
import java.util.UUID;
import org.h2.tools.RunScript;

/** Herramienta offline. Ejecutar desde el módulo sobre una copia fría de Catálogo. */
class MigrarColecciones {
    static String url(Path archivo) {
        String ruta = archivo.toAbsolutePath().toString().replace('\\', '/');
        if (!ruta.endsWith(".mv.db") || ruta.contains(";")) throw new IllegalArgumentException("Ruta H2 inválida");
        return "jdbc:h2:file:" + ruta.substring(0, ruta.length() - ".mv.db".length());
    }

    static void copiar(Connection origen, Connection destino, String tabla, String columnas, String orden) throws SQLException {
        String leer = "SELECT " + columnas + " FROM " + tabla + " ORDER BY " + orden;
        int n = columnas.split(",").length;
        String parametros = String.join(",", java.util.Collections.nCopies(n, "?"));
        try (Statement s = origen.createStatement(); ResultSet filas = s.executeQuery(leer);
             PreparedStatement insert = destino.prepareStatement("INSERT INTO " + tabla + " (" + columnas + ") VALUES (" + parametros + ")")) {
            while (filas.next()) {
                for (int i = 1; i <= n; i++) insert.setObject(i, filas.getObject(i));
                insert.executeUpdate();
            }
        }
        try (Statement a = origen.createStatement(); Statement b = destino.createStatement();
             ResultSet uno = a.executeQuery(leer); ResultSet dos = b.executeQuery(leer)) {
            int total = 0;
            while (uno.next()) {
                if (!dos.next()) throw new SQLException("Fila ausente en " + tabla);
                for (int i = 1; i <= n; i++)
                    if (!Objects.equals(uno.getObject(i), dos.getObject(i))) throw new SQLException("Diferencia en " + tabla);
                total++;
            }
            if (dos.next()) throw new SQLException("Fila adicional en " + tabla);
            System.out.println(tabla + ": " + total + " filas verificadas");
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Indica copia de origen y archivo de destino .mv.db");
        Path origen = Path.of(args[0]).toRealPath(), destino = Path.of(args[1]).toAbsolutePath();
        url(destino);
        if (Files.exists(destino)) throw new FileAlreadyExistsException(destino.toString());
        Files.createDirectories(destino.getParent());
        Path temporal = destino.resolveSibling("migracion-" + UUID.randomUUID() + ".mv.db");
        try (Connection a = DriverManager.getConnection(url(origen) + ";IFEXISTS=TRUE;ACCESS_MODE_DATA=r", "sa", "");
             Connection b = DriverManager.getConnection(url(temporal), "sa", "");
             var schema = Files.newBufferedReader(Path.of("src/main/resources/schema.sql"))) {
            RunScript.execute(b, schema);
            b.setAutoCommit(false);
            copiar(a,b,"colecciones","id,nombre,descripcion,activa,publicada","id");
            copiar(a,b,"coleccion_productos","coleccion_id,producto_id","coleccion_id,producto_id");
            try (Statement s = a.createStatement(); ResultSet id = s.executeQuery(
                    "SELECT IDENTITY_BASE FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA='PUBLIC' AND TABLE_NAME='COLECCIONES' AND COLUMN_NAME='ID'");
                 Statement d = b.createStatement()) {
                if (!id.next()) throw new SQLException("Falta la identidad de colecciones");
                d.execute("ALTER TABLE colecciones ALTER COLUMN id RESTART WITH " + id.getLong(1));
            }
            b.commit();
        }
        Files.move(temporal, destino);
    }
}
