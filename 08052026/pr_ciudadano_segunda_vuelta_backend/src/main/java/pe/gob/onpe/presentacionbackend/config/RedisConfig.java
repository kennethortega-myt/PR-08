package pe.gob.onpe.presentacionbackend.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;


@Configuration
public class RedisConfig {
    @Value("${spring.data.redis.host}")
    private String redisHost;

    @Value("${spring.data.redis.port}")
    private int redisPort;

    @Value("${spring.data.redis.password:}")
    private String redisPassword;

    @Value("${spring.data.redis.ssl.enabled}")
    private boolean sslEnabled;

    @Value("${spring.data.redis.timeout:5000}")
    private long connectionTimeout;

    @Bean
    public LettuceConnectionFactory redisConnectionFactory() {

        RedisStandaloneConfiguration configuration =
                new RedisStandaloneConfiguration(redisHost, redisPort);

        if (redisPassword != null && !redisPassword.isBlank()) {
            configuration.setPassword(redisPassword);
        }

        // Configurar timeouts para evitar cuelgues
        io.lettuce.core.SocketOptions socketOptions = io.lettuce.core.SocketOptions.builder()
                .connectTimeout(Duration.ofMillis(connectionTimeout))
                .build();

        io.lettuce.core.ClientOptions clientOptions = io.lettuce.core.ClientOptions.builder()
                .socketOptions(socketOptions)
                .build();

        // Configurar SSL si está habilitado
        LettuceClientConfiguration.LettuceClientConfigurationBuilder clientConfigBuilder =
                LettuceClientConfiguration.builder()
                        .clientOptions(clientOptions)
                        .commandTimeout(Duration.ofMillis(connectionTimeout));

        if (sslEnabled) {
            clientConfigBuilder.useSsl();
        }

        LettuceClientConfiguration clientConfig = clientConfigBuilder.build();

        return new LettuceConnectionFactory(configuration, clientConfig);
    }

    @Bean
    public RedisCacheManager cacheManager() {
        RedisCacheConfiguration cacheConfig = myDefaultCacheConfig(Duration.ofSeconds(30)).disableCachingNullValues();

        long minutosRedis = 10;
        return RedisCacheManager.builder(redisConnectionFactory())
                .cacheDefaults(cacheConfig)
                .withCacheConfiguration("ubigeos_departamento_cache", myDefaultCacheConfig(Duration.ofDays(1)))
                .withCacheConfiguration("ubigeos_provincias_cache", myDefaultCacheConfig(Duration.ofDays(1)))
                .withCacheConfiguration("ubigeos_distritos_cache", myDefaultCacheConfig(Duration.ofDays(1)))
                .withCacheConfiguration("ubigeos_local_votacion_cache", myDefaultCacheConfig(Duration.ofDays(1)))
                .withCacheConfiguration("ubigeos_dep_prov_dist_cache", myDefaultCacheConfig(Duration.ofDays(1)))
                .withCacheConfiguration("eleccion_presidencial_ubicacion_geografica_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("eleccion_presidencial_ubicacion_geografica_nombre_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("eleccion_presidencial_organizacion_politica_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("senadores_unico_ubicacion_geografica_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("senadores_unico_ubicacion_geografica_nombre_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("senadores_unico_por_candidato_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("senadores_unico_por_op_nombre_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("senadores_unico_organizacion_politica_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("senadores_multiple_ubicacion_geografica_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("senadores_multiple_candidato_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("senadores_multiple_candidato_op_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("senadores_multiple_op_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("diputados_ubicacion_geografica_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("diputados_ubicacion_geografica_nombre_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("diputados_por_candidato_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("diputados_por_candidato_nombre_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("diputados_organizacion_politica_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("parlamento_andino_ubicacion_geografica_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("parlamento_andino_ug_paginado_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("parlamento_andino_ubicacion_geografica_nombre_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("parlamento_andino_por_candidato_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("parlamento_andino_por_op_nombre_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("parlamento_andino_organizacion_politica_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("revocatoria_participantes_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("revocatoria_participantes_v1_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("revocatoria_totales_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("revocatoria_ubicacion_geografica_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("mesa_totales_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("resumen_totales_por_eleccion_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("resumen_participantes_por_eleccion_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("resumen_mapa_calor_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("participacion_xdep_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("participacion_totales_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("participacion_ubigeos_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("participacion_ubigeos_total_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("participacion_mapa_calor_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("participacion_ubigeos_reporte_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("acta_por_id_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("actas_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("actas_observadas_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("acta_mesa_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("acta_locales_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("acta_candidatos_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("reporte_automatico_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("distrito_electoral_all_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("proceso_electoral_activo_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("proceso_electoral_tipo_ambito_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("proceso_electoral_tipo_ambito_id_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("eleccion_por_proceso_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("eleccion_por_id_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .withCacheConfiguration("resumen_elecciones_cache", myDefaultCacheConfig(Duration.ofMinutes(minutosRedis)))
                .build();
    }

    private RedisCacheConfiguration myDefaultCacheConfig(Duration duration) {

        BasicPolymorphicTypeValidator ptv = BasicPolymorphicTypeValidator.builder()
                .allowIfBaseType(Object.class)
                .build();

        ObjectMapper mapper = new ObjectMapper();
        mapper.activateDefaultTyping(ptv, ObjectMapper.DefaultTyping.EVERYTHING, JsonTypeInfo.As.PROPERTY);

        GenericJackson2JsonRedisSerializer serializer =
                new GenericJackson2JsonRedisSerializer(mapper);

        return RedisCacheConfiguration
                .defaultCacheConfig()
                .entryTtl(duration)
                .prefixCacheNameWith("pr:")
                .serializeKeysWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(new StringRedisSerializer())
                )
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(serializer)
                );
    }

}
