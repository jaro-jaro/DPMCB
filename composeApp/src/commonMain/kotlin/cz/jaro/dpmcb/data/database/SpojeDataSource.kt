package cz.jaro.dpmcb.data.database

import app.cash.sqldelight.db.SqlDriver
import cz.jaro.dpmcb.Database
import cz.jaro.dpmcb.data.generated.SpojeQueries

class SpojeDataSource(
    private val driver: SqlDriver,
    private val sq: SpojeQueries,
) {
    val q = SpojeQueries(sq)

    suspend fun dropAllTables() {
        sq.dropAllTables().await()
    }

    suspend fun createTables() {
        Database.Schema.create(driver).await()
    }

    val needsToDownloadData = true
}
