package app.hannun.core.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.withTransaction
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Discovery
import app.hannun.core.domain.model.DiscoveryMode
import app.hannun.core.domain.port.DiscoveryStore
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopLogger
import kotlinx.coroutines.sync.withLock
import java.time.Instant

@Entity(tableName = "discovery")
data class DiscoveryEntity(
    @PrimaryKey @ColumnInfo(name = "discovery_id") val id: String,
    @ColumnInfo(name = "card_id") val cardId: String,
    @ColumnInfo(name = "found_at") val foundAt: Long,
    val mode: String,
    @ColumnInfo(name = "guessed_correctly") val guessedCorrectly: Boolean?,
    val photo: String?,
    val note: String?,
)

@Dao
interface DiscoveryDao {
    @Query("SELECT * FROM discovery ORDER BY found_at DESC, discovery_id DESC")
    suspend fun all(): List<DiscoveryEntity>

    @Query("SELECT * FROM discovery WHERE discovery_id = :id")
    suspend fun find(id: String): DiscoveryEntity?

    @Insert
    suspend fun insert(row: DiscoveryEntity)

    @Query("DELETE FROM discovery WHERE discovery_id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM discovery")
    suspend fun deleteAll()
}

/** Not part of progress reset: the passport is a personal record with its own delete actions. */
class RoomDiscoveryStore(
    private val database: LearningDatabase,
    private val logger: Logger = NoopLogger,
) : DiscoveryStore {
    private val dao get() = database.discoveryDao()

    override suspend fun all(): List<Discovery> = dao.all().mapNotNull(::decode)

    override suspend fun insert(discovery: Discovery) =
        write {
            try {
                dao.insert(
                    DiscoveryEntity(
                        discovery.id,
                        discovery.cardId.value,
                        discovery.foundAt.toEpochMilli(),
                        discovery.mode.name,
                        discovery.guessedCorrectly,
                        discovery.photo,
                        discovery.note,
                    ),
                )
            } catch (failure: SQLiteConstraintException) {
                throw IllegalStateException("Duplicate discovery", failure)
            }
        }

    override suspend fun delete(id: String): Discovery? =
        write {
            val row = dao.find(id) ?: return@write null
            dao.delete(id)
            decode(row)
        }

    override suspend fun deleteAll(): List<Discovery> =
        write {
            val rows = dao.all()
            dao.deleteAll()
            rows.mapNotNull(::decode)
        }

    private suspend fun <T> write(block: suspend () -> T): T = database.writeMutex.withLock { database.withTransaction { block() } }

    private fun decode(row: DiscoveryEntity): Discovery? =
        try {
            Discovery(
                row.id,
                CardId(row.cardId),
                Instant.ofEpochMilli(row.foundAt),
                DiscoveryMode.valueOf(row.mode),
                row.guessedCorrectly,
                row.photo,
                row.note,
            )
        } catch (_: Exception) {
            logger.warn("DiscoveryStore") { "Skipped invalid discovery row" }
            null
        }
}
