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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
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
 *
 * <p><b>Moi lop test mot database rieng.</b> Dung chung mot database thi cac lop giam nhau: lop nay
 * {@code DELETE FROM core.category} thi bo loc {@code categories} cua tram het ma hop le, lop kia
 * {@code DELETE FROM core.admin_boundary} thi vuong khoa ngoai cua {@code core.station}. Vi the dung
 * mot database <b>template</b> da ap het {@code db/sql}, roi moi ten goi mot ban chep
 * ({@code CREATE DATABASE ... TEMPLATE ...}) — chep file nen nhanh hon chay lai tung file SQL.
 */
public final class EvFleetDatabase {

    /** Anh co san PostGIS. Testcontainers phai duoc bao day la ban thay the cua postgres. */
    private static final DockerImageName IMAGE =
            DockerImageName.parse("postgis/postgis:17-3.5").asCompatibleSubstituteFor("postgres");

    /** Database goc da ap het db/sql. Khong test nao noi thang vao day. */
    private static final String TEMPLATE = "evfleet_template";

    private static final String DEFAULT_NAME = "shared";
    /** Test chay tu thu muc app/backend-java. */
    private static final Path SQL_FOLDER = Path.of("../db/sql");

    /** Ten database ghep thang vao cau CREATE DATABASE nen phai kiem. */
    private static final Pattern NAME = Pattern.compile("^[a-z][a-z0-9_]*$");

    private static PostgreSQLContainer container;
    private static boolean templateReady;
    private static final Set<String> created = new HashSet<>();

    /** Database dung chung, cho test khong sua du lieu. */
    public static String url() {
        return url(DEFAULT_NAME);
    }

    /**
     * Database rieng mang ten nay, chep tu template. Goi lai cung mot ten thi van la database do.
     *
     * <p>Mot container dung chung cho ca lan chay test (mau singleton cua Testcontainers), thay vi moi
     * lop test mot container. Ryuk don dep khi JVM thoat.
     */
    public static synchronized String url(String name) {
        prepare(name);
        return "postgresql://"
                + container.getUsername()
                + ':'
                + container.getPassword()
                + '@'
                + container.getHost()
                + ':'
                + container.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT)
                + '/'
                + database(name);
    }

    /** Ket noi JDBC toi database dung chung, dung cho fixture cua test. */
    public static Connection connect() throws SQLException {
        return connect(DEFAULT_NAME);
    }

    /** Ket noi JDBC toi database rieng mang ten nay. */
    public static synchronized Connection connect(String name) throws SQLException {
        prepare(name);
        return DriverManager.getConnection(
                jdbcUrl(database(name)), container.getUsername(), container.getPassword());
    }

    private static String database(String name) {
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("ten database cho test khong hop le: " + name);
        }
        return "evfleet_" + name;
    }

    /** Dung container, dung template, roi chep ra database mang ten nay — moi thu chi lam mot lan. */
    private static void prepare(String name) {
        String database = database(name);
        if (created.contains(database)) {
            return;
        }
        buildTemplate();
        try (Connection connection = admin();
                Statement statement = connection.createStatement()) {
            // Chep file cua template, khong chay lai tung file SQL.
            statement.execute("CREATE DATABASE " + database + " TEMPLATE " + TEMPLATE);
        } catch (SQLException exc) {
            throw new IllegalStateException("khong tao duoc database " + database, exc);
        }
        created.add(database);
    }

    private static void buildTemplate() {
        if (templateReady) {
            return;
        }
        if (container == null) {
            container = new PostgreSQLContainer(IMAGE);
            container.start();
        }
        try {
            try (Connection connection = admin();
                    Statement statement = connection.createStatement()) {
                statement.execute(
                        "CREATE DATABASE " + TEMPLATE + " TEMPLATE template0 LOCALE_PROVIDER icu ICU_LOCALE 'vi'");
            }
            // Ket noi nay phai dong han truoc khi chep: PostgreSQL khong chep database dang co phien.
            try (Connection connection = DriverManager.getConnection(
                            jdbcUrl(TEMPLATE), container.getUsername(), container.getPassword());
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
        } catch (SQLException | IOException exc) {
            throw new IllegalStateException("khong dung duoc database cho test", exc);
        }
        templateReady = true;
    }

    private static Connection admin() throws SQLException {
        return DriverManager.getConnection(
                container.getJdbcUrl(), container.getUsername(), container.getPassword());
    }

    private static String jdbcUrl(String database) {
        return "jdbc:postgresql://"
                + container.getHost()
                + ':'
                + container.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT)
                + '/'
                + database;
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
