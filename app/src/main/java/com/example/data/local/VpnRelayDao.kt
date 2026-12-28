package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.model.VpnRelay
import kotlinx.coroutines.flow.Flow

@Dao
interface VpnRelayDao {

    @Query("SELECT * FROM vpn_relays ORDER BY isFavorite DESC, score DESC")
    fun observeAll(): Flow<List<VpnRelay>>

    @Query("SELECT * FROM vpn_relays WHERE ip = :ip LIMIT 1")
    fun observeByIp(ip: String): Flow<VpnRelay?>

    @Query("SELECT ip FROM vpn_relays WHERE isFavorite = 1")
    suspend fun getFavoriteIps(): List<String>

    @Query("SELECT * FROM vpn_relays WHERE measuredPingMs IS NOT NULL")
    suspend fun getProbedRelays(): List<VpnRelay>

    @Query("SELECT COUNT(*) FROM vpn_relays")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(relays: List<VpnRelay>)

    @Query("DELETE FROM vpn_relays WHERE ip NOT IN (:keepIps) AND isFavorite = 0")
    suspend fun pruneStale(keepIps: List<String>)

    @Query("UPDATE vpn_relays SET isFavorite = :favorite WHERE ip = :ip")
    suspend fun setFavorite(ip: String, favorite: Boolean)

    @Query(
        """
        UPDATE vpn_relays 
        SET measuredPingMs = :pingMs, isReachable = :reachable, lastProbedAt = :probedAt
        WHERE ip = :ip
        """
    )
    suspend fun updateProbe(ip: String, pingMs: Int?, reachable: Boolean, probedAt: Long)

    @Query("DELETE FROM vpn_relays")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceFeedPreservingUserData(fresh: List<VpnRelay>) {
        if (fresh.isEmpty()) return
        val favoriteIps = getFavoriteIps().toSet()
        val probedMap = getProbedRelays().associateBy { it.ip }
        val merged = fresh.map { relay ->
            val previousProbe = probedMap[relay.ip]
            relay.copy(
                isFavorite = relay.ip in favoriteIps,
                measuredPingMs = previousProbe?.measuredPingMs,
                isReachable = previousProbe?.isReachable,
                lastProbedAt = previousProbe?.lastProbedAt,
            )
        }
        upsertAll(merged)
        pruneStale(fresh.map { it.ip })
    }
}
