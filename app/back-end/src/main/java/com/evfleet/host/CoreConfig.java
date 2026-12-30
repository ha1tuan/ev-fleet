package com.evfleet.host;

import com.evfleet.core.application.category.CategoryRepository;
import com.evfleet.core.application.category.CategoryService;
import com.evfleet.core.application.category.CategoryUseCase;
import com.evfleet.core.application.routing.RouteEngine;
import com.evfleet.core.application.routing.RouteService;
import com.evfleet.core.application.routing.RouteUseCase;
import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.scenario.ScenarioEventRepository;
import com.evfleet.core.application.scenario.ScenarioEventService;
import com.evfleet.core.application.scenario.ScenarioEventUseCase;
import com.evfleet.core.application.scenario.ScenarioRepository;
import com.evfleet.core.application.scenario.ScenarioService;
import com.evfleet.core.application.scenario.ScenarioUseCase;
import com.evfleet.core.application.station.CellIndexer;
import com.evfleet.core.application.station.StationRepository;
import com.evfleet.core.application.station.StationService;
import com.evfleet.core.application.station.StationUseCase;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.ward.WardRepository;
import com.evfleet.core.application.ward.WardService;
import com.evfleet.core.application.ward.WardUseCase;
import com.evfleet.core.infrastructure.cache.JsonCodec;
import com.evfleet.core.infrastructure.cache.MemoryCache;
import com.evfleet.core.infrastructure.cache.RedisCache;
import com.evfleet.core.infrastructure.persistence.Routines;
import com.evfleet.core.infrastructure.persistence.SpringTransactor;
import com.evfleet.core.infrastructure.repositories.category.CategoryRepositoryImpl;
import com.evfleet.core.infrastructure.repositories.scenario.ScenarioEventRepositoryImpl;
import com.evfleet.core.infrastructure.repositories.scenario.ScenarioRepositoryImpl;
import com.evfleet.core.infrastructure.repositories.station.StationRepositoryImpl;
import com.evfleet.core.infrastructure.services.geo.H3CellIndexer;
import com.evfleet.core.infrastructure.services.graphhopper.GraphHopperEngine;
import com.evfleet.core.infrastructure.repositories.ward.WardRepositoryImpl;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

/**
 * Noi day cac tang. Day la <b>noi duy nhat</b> biet ca interface lan lop hien thuc.
 *
 * <p>Vi the {@code core} khong co annotation cua Spring: khong {@code @Component}, khong
 * {@code @Service}. Doi lop hien thuc chi phai sua file nay.
 */
@Configuration
public class CoreConfig {

    private static final Logger log = LoggerFactory.getLogger(CoreConfig.class);

    /** Cache hong thi con database de doc, nen bo cuoc som. Giong {@code TIMEOUT_S} ban Python. */
    private static final Duration REDIS_TIMEOUT = Duration.ofMillis(200);

    /** Bat tay TCP voi GraphHopper tren cung may: lau hon the nay nghia la no khong chay. */
    private static final Duration HTTP_CONNECT_TIMEOUT = Duration.ofSeconds(2);

    @Bean
    public Transactor transactor(PlatformTransactionManager manager) {
        return new SpringTransactor(manager);
    }

    @Bean
    public Routines routines(JdbcClient jdbc) {
        return new Routines(jdbc);
    }

    /** Dung chung {@code ObjectMapper} voi tang HTTP, nen cache cung la snake_case. */
    @Bean
    public JsonCodec jsonCodec(ObjectMapper mapper) {
        return new JsonCodec(mapper);
    }

    /**
     * {@code CACHE_BACKEND=redis} thi dung chung cache voi ban Python, {@code memory} thi moi tien
     * trinh mot cache rieng.
     */
    @Bean
    public Cache cache(Settings settings, JsonCodec codec) {
        if (!"redis".equals(settings.cacheBackend())) {
            log.info("cache trong bo nho tien trinh");
            return new MemoryCache(codec);
        }
        RedisURI uri = RedisURI.create(settings.redisUrl());
        uri.setTimeout(REDIS_TIMEOUT);
        log.info("cache tren Redis, dung chung khoa voi ban Python");
        return new RedisCache(RedisClient.create(uri), codec);
    }

    @Bean
    public CategoryRepository categoryRepository(Routines routines, JsonCodec codec) {
        return new CategoryRepositoryImpl(routines, codec);
    }

    @Bean
    public CategoryUseCase categoryUseCase(
            CategoryRepository repository, Transactor transactor, Cache cache) {
        return new CategoryService(repository, transactor, cache);
    }

    /** Dong ho tach rieng de test dat duoc moc thoi gian cua so mo phong. */
    @Bean
    public java.time.Clock clock() {
        return java.time.Clock.systemUTC();
    }

    @Bean
    public StationRepository stationRepository(Routines routines, JsonCodec codec) {
        return new StationRepositoryImpl(routines, codec);
    }

    /** Nap thu vien native H3 mot lan luc khoi dong. */
    @Bean
    public CellIndexer cellIndexer() {
        return new H3CellIndexer();
    }

    @Bean
    public StationUseCase stationUseCase(
            StationRepository repository,
            Transactor transactor,
            Cache cache,
            CellIndexer cellIndexer,
            java.time.Clock clock) {
        return new StationService(repository, transactor, cache, cellIndexer, clock);
    }

    @Bean
    public ScenarioRepository scenarioRepository(Routines routines, JsonCodec codec) {
        return new ScenarioRepositoryImpl(routines, codec);
    }

    @Bean
    public ScenarioUseCase scenarioUseCase(
            ScenarioRepository repository, Transactor transactor, Cache cache) {
        return new ScenarioService(repository, transactor, cache);
    }

    @Bean
    public ScenarioEventRepository scenarioEventRepository(Routines routines, JsonCodec codec) {
        return new ScenarioEventRepositoryImpl(routines, codec);
    }

    @Bean
    public ScenarioEventUseCase scenarioEventUseCase(
            ScenarioEventRepository repository, Transactor transactor, Cache cache) {
        return new ScenarioEventService(repository, transactor, cache);
    }

    /**
     * Mot client dung chung cho moi request sang GraphHopper, de giu lai ket noi TCP.
     *
     * <p>Thoi gian cho ca request dat o tung request trong {@link GraphHopperEngine}.
     */
    @Bean
    public HttpClient httpClient() {
        return HttpClient.newBuilder().connectTimeout(HTTP_CONNECT_TIMEOUT).build();
    }

    @Bean
    public RouteEngine routeEngine(HttpClient client, ObjectMapper mapper, Settings settings) {
        return new GraphHopperEngine(client, mapper, settings.graphhopperUrl());
    }

    @Bean
    public RouteUseCase routeUseCase(RouteEngine engine) {
        return new RouteService(engine);
    }

    @Bean
    public WardRepository wardRepository(Routines routines, JsonCodec codec) {
        return new WardRepositoryImpl(routines, codec);
    }

    @Bean
    public WardUseCase wardUseCase(WardRepository repository, Transactor transactor, Cache cache) {
        return new WardService(repository, transactor, cache);
    }
}
