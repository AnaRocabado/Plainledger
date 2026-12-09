package com.plainledger.accounts.repository;

import org.springframework.data.jdbc.core.JdbcAggregateOperations;

/** Spring Data repository fragment: always an {@code INSERT}, with bind parameters. */
class AppUserInsertsImpl implements AppUserInserts {

    private final JdbcAggregateOperations aggregates;

    AppUserInsertsImpl(JdbcAggregateOperations aggregates) {
        this.aggregates = aggregates;
    }

    @Override
    public AppUserRow insert(AppUserRow row) {
        return aggregates.insert(row);
    }
}
