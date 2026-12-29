package com.evfleet.testsupport;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.stream.Stream;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * PostgreSQL + PostGIS that trong Docker, dung cho integration test.
 *
 * <p>Dung lai dung cach {@code db/init-local.sh} va {@code conftest.py} cua ban Python lam:
 *
 * <ul>
 *   <li>database tao bang {@code LOCALE_PROVIDER icu ICU_LOCALE 'vi'} — locale {@code C} lam
 *       {@code ILIKE} khong khop chu hoa co dau (TRAM voi tram);
 *   <li>{@code CREATE SCHEMA core}, {@code CREATE EXTENSION postgis}, role {@code da_ro};
 *   <li>ap lan luot moi file trong {@code app/db/sql/}.
 * </ul>
 *
 * <p>Khong dung {@code app/db/schema.sql} vi file do moi gop toi 0001.
 */
public final class EvFleetDatabase {

    /** Anh co san PostGIS. Testcontainers phai duoc bao day la ban thay the cua postgres. */
    private static final DockerImageName IMAGE =
            DockerImageName.parse("postgis/postgis:17-3.5").asCompatibleSubstituteFor("postgres");

    private static final String DATABASE = "evfleet_test";
    /** Test chay tu thu muc app/backend-java. */
    private static final Path SQL_FOLDER = Path.of("../db/sql");

    private static PostgreSQLContainer container;
    private static String url;

    /**
     * Mot container dung chung cho ca lan chay test (mau singleton cua Testcontainers), thay vi moi
     * lop test mot container. Ryuk don dep khi JVM thoat.
     */
    public static synchronized String url() {
        if (url == null) {
            container = new PostgreSQLContainer(IMAGE);
            container.start();
            url = build(container);
        }
        return url;
    }

    /** Ket noi JDBC toi chinh database do {@link #url()} tao ra, dung cho fixture cua test. */
    public static synchronized Connection connect() throws SQLException {
        url();
        return DriverManager.getConnection(
                jdbcUrl(container), container.getUsername(), container.getPassword());
    }

    private static String jdbcUrl(PostgreSQLContainer running) {
        return "jdbc:postgresql://"
                + running.getHost()
                + ':'
                + running.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT)
                + '/'
                + DATABASE;
    }

    private static String build(PostgreSQLContainer container) {
        String admin = container.getJdbcUrl();
        String user = container.getUsername();
        String password = container.getPassword();
        try {
            try (Connection connection = DriverManager.getConnection(admin, user, password);
                    Statement statement = connection.createStatement()) {
                statement.execute(
                        "CREATE DATABASE " + DATABASE + " TEMPLATE template0 LOCALE_PROVIDER icu ICU_LOCALE 'vi'");
            }
            try (Connection connection = DriverManager.getConnection(jdbcUrl(container), user, password);
                    Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA core");
                statement.execute("CREATE EXTENSION postgis");
                if (!exists(statement, "SELECT 1 FROM pg_roles WHERE rolname = 'da_ro'")) {
                    statement.execute("CREATE ROLE da_ro NOLOGIN");
                }
                statement.execute("GRANT USAGE ON SCHEMA core TO da_ro");
                for (Path file : sqlFiles()) {
                    statement.execute(Files.readString(file, StandardCharsets.UTF_8));
                }
            }
            return "postgresql://"
                    + user
                    + ':'
                    + password
                    + '@'
                    + container.getHost()
                    + ':'
                    + container.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT)
                    + '/'
                    + DATABASE;
        } catch (SQLException | IOException exc) {
            throw new IllegalStateException("khong dung duoc database cho test", exc);
        }
    }

    public static List<Path> sqlFiles() {
        if (!Files.isDirectory(SQL_FOLDER)) {
            throw new IllegalStateException("khong thay " + SQL_FOLDER.toAbsolutePath());
        }
        try (Stream<Path> files = Files.list(SQL_FOLDER)) {
            return files.filter(path -> path.toString().endsWith(".sql")).sorted().toList();
        } catch (IOException exc) {
            throw new IllegalStateException("khong doc duoc " + SQL_FOLDER, exc);
        }
    }

    private static boolean exists(Statement statement, String sql) throws SQLException {
        try (ResultSet rows = statement.executeQuery(sql)) {
            return rows.next();
        }
    }

    private EvFleetDatabase() {}
}
