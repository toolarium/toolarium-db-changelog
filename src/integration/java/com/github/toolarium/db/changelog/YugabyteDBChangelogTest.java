/*
 * YugabyteDBChangelogTest.java
 *
 * Copyright by toolarium, all rights reserved.
 */
package com.github.toolarium.db.changelog;

import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.YugabyteDBYSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;


/**
 * Integration tests against a real YugabyteDB container.
 * YugabyteDB is PostgreSQL wire-compatible and uses the PostgreSQL JDBC driver, so the PostgreSQL URL is built here:
 * the URL of the container is only supported by the YugabyteDB JDBC driver.
 *
 * @author patrick
 */
@Testcontainers
public class YugabyteDBChangelogTest extends AbstractChangelogIntegrationTest {

    private static final int YSQL_PORT = 5433;

    @Container
    private static final YugabyteDBYSQLContainer YUGABYTE = new YugabyteDBYSQLContainer("yugabytedb/yugabyte:2.20.1.0-b97");


    /**
     * @see com.github.toolarium.db.changelog.AbstractChangelogIntegrationTest#getDataSource()
     */
    @Override
    protected DataSource getDataSource() {
        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setUrl("jdbc:postgresql://" + YUGABYTE.getHost() + ":" + YUGABYTE.getMappedPort(YSQL_PORT) + "/" + YUGABYTE.getDatabaseName());
        ds.setUser(YUGABYTE.getUsername());
        ds.setPassword(YUGABYTE.getPassword());
        return ds;
    }
}
