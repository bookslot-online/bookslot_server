package com.panasiuk.pidkati.config.mongodb;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.config.AbstractMongoClientConfiguration;

/**
 * Registers {@link MongoClient} from {@code spring.data.mongodb.uri}. TLS follows the URI (and
 * {@code mongodb+srv}); local {@code mongodb://} without TLS is not forced to SSL (unlike a global
 * {@code enabled(true)} override, which breaks plain mongod on localhost).
 *
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Configuration
@ConditionalOnProperty(
    prefix = "spring.data.mongodb",
    name = {"uri", "database"},
    matchIfMissing = false
)
public class MongoConfig extends AbstractMongoClientConfiguration {

    @Value("${spring.data.mongodb.uri}")
    private String connectionString;

    @Value("${spring.data.mongodb.database}")
    private String database;

    @Override
    protected String getDatabaseName() {
        return database;
    }

    @Override
    @Bean
    public MongoClient mongoClient() {
        ConnectionString connString = new ConnectionString(connectionString);
        
        MongoClientSettings.Builder builder = MongoClientSettings.builder()
                .applyConnectionString(connString)
                .retryWrites(true);

        // Do not force SSL here — that breaks local mongod (plain wire protocol). URI drives TLS:
        // mongodb+srv / tls=true → encrypted; mongodb://…?tls=false → plain (same as Compass).
        Boolean ssl = connString.getSslEnabled();
        if (Boolean.TRUE.equals(ssl) || connectionString.startsWith("mongodb+srv://")) {
            builder.applyToSslSettings(sslBuilder -> {
                sslBuilder.enabled(true);
                sslBuilder.invalidHostNameAllowed(false);
            });
        } else if (Boolean.FALSE.equals(ssl) || ssl == null) {
            builder.applyToSslSettings(sslBuilder -> sslBuilder.enabled(false));
        }

        return MongoClients.create(builder.build());
    }
}

