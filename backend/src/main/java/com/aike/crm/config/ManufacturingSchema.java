package com.aike.crm.config;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
/** Additive, idempotent schema setup; never rewrites existing CRM tables. */
@Configuration
public class ManufacturingSchema {
 @Bean public DataSourceInitializer manufacturingSchemaInitializer(DataSource source) {
  var initializer = new DataSourceInitializer();
  initializer.setDataSource(source);
  initializer.setDatabasePopulator(new ResourceDatabasePopulator(new ClassPathResource("sql/manufacturing.sql"), new ClassPathResource("sql/service-delivery.sql"), new ClassPathResource("sql/quote-lifecycle.sql"), new ClassPathResource("sql/contracts.sql")));
  return initializer;
 }
}
