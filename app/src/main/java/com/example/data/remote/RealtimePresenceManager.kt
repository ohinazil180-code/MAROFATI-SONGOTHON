package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class LiveMemberPresence(
    val userId: String = "",
    val online: Boolean = false,
    val name: String = "",
    val role: String = "member",
    val lastSeen: Long = 0L
)

data class LiveBotStatus(
    val engine: String = "gemini", // "gemini" or "ollama"
    val state: String = "ready",   // "ready", "streaming", "limit_reached"
    val usedToday: Long = 0L,
    val dailyLimit: Long = 15L,
    val updatedAt: Long = 0L
)

object RealtimePresenceManager {
    private const val TAG = "RealtimePresence"
    private const val FALLBACK_RTDB_URL = "https://gen-lang-client-0821515368-default-rtdb.firebaseio.com"

    private fun getDatabaseOrNull(): FirebaseDatabase? = try {
        val optionsUrl = runCatching { FirebaseApp.getInstance().options.databaseUrl }.getOrNull()
        if (!optionsUrl.isNullOrBlank()) {
            Firebase.database
        } else {
            Firebase.database(FALLBACK_RTDB_URL)
        }
    } catch (e: Exception) {
        Log.w(TAG, "Realtime Database unavailable: ${e.message}")
        null
    }

    fun goOnline(uid: String, name: String, role: String) {
        if (uid.isBlank()) return
        val db = getDatabaseOrNull() ?: return
        try {
            val userRef = db.getReference("presence").child(uid)
            val connectedRef = db.getReference(".info/connected")
            connectedRef.addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val connected = snapshot.getValue(Boolean::class.java) ?: false
                    if (connected) {
                        userRef.onDisconnect().updateChildren(
                            mapOf(
                                "online" to false,
                                "lastSeen" to ServerValue.TIMESTAMP
                            )
                        )
                        userRef.setValue(
                            mapOf(
                                "online" to true,
                                "name" to name.take(100),
                                "role" to role,
                                "lastSeen" to ServerValue.TIMESTAMP
                            )
                        )
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "Presence listener cancelled: ${error.message}")
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update RTDB online presence: ${e.message}")
        }
    }

    fun goOffline(uid: String) {
        if (uid.isBlank()) return
        val db = getDatabaseOrNull() ?: return
        try {
            db.getReference("presence").child(uid).updateChildren(
                mapOf(
                    "online" to false,
                    "lastSeen" to ServerValue.TIMESTAMP
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to set RTDB offline: ${e.message}")
        }
    }

    fun observeOnlineUsers(): Flow<Map<String, LiveMemberPresence>> = callbackFlow {
        val db = getDatabaseOrNull()
        if (db == null) {
            trySend(emptyMap())
            awaitClose { }
            return@callbackFlow
        }
        val ref = db.getReference("presence")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = mutableMapOf<String, LiveMemberPresence>()
                for (child in snapshot.children) {
                    val uid = child.key ?: continue
                    val online = child.child("online").getValue(Boolean::class.java) ?: false
                    val name = child.child("name").getValue(String::class.java).orEmpty()
                    val role = child.child("role").getValue(String::class.java) ?: "member"
                    val lastSeen = child.child("lastSeen").getValue(Long::class.java) ?: 0L
                    map[uid] = LiveMemberPresence(uid, online, name, role, lastSeen)
                }
                trySend(map)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Presence read cancelled: ${error.message}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun updateBotStatus(
        uid: String,
        engine: String,
        state: String,
        usedToday: Long,
        dailyLimit: Long
    ) {
        if (uid.isBlank()) return
        val db = getDatabaseOrNull() ?: return
        try {
            db.getReference("botStatus").child(uid).setValue(
                mapOf(
                    "engine" to engine,
                    "state" to state,
                    "usedToday" to usedToday,
                    "dailyLimit" to dailyLimit,
                    "updatedAt" to ServerValue.TIMESTAMP
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync RTDB bot status: ${e.message}")
        }
    }

    fun observeBotStatus(uid: String): Flow<LiveBotStatus> = callbackFlow {
        val db = getDatabaseOrNull()
        if (db == null || uid.isBlank()) {
            trySend(LiveBotStatus())
            awaitClose { }
            return@callbackFlow
        }
        val ref = db.getReference("botStatus").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    trySend(LiveBotStatus())
                } else {
                    trySend(
                        LiveBotStatus(
                            engine = snapshot.child("engine").getValue(String::class.java) ?: "gemini",
                            state = snapshot.child("state").getValue(String::class.java) ?: "ready",
                            usedToday = snapshot.child("usedToday").getValue(Long::class.java) ?: 0L,
                            dailyLimit = snapshot.child("dailyLimit").getValue(Long::class.java) ?: 15L,
                            updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
                        )
                    )
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Bot status read cancelled: ${error.message}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun checkRtdbHealth(): Pair<Boolean, String> {
        val db = getDatabaseOrNull() ?: return false to "Realtime Database ইনস্ট্যান্স পাওয়া যায়নি"
        return kotlinx.coroutines.withTimeoutOrNull(6_000L) {
            kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                val ref = db.getReference(".info/connected")
                val listener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val connected = snapshot.getValue(Boolean::class.java) ?: false
                        ref.removeEventListener(this)
                        if (cont.isActive) {
                            cont.resumeWith(
                                Result.success(
                                    if (connected) true to "Realtime Database সক্রিয় ও সংযুক্ত"
                                    else false to "Realtime Database সংযোগ বিচ্ছিন্ন (.info/connected = false)"
                                )
                            )
                        }
                    }

                    override fun onCancelled(error: DatabaseError) {
                        ref.removeEventListener(this)
                        if (cont.isActive) {
                            cont.resumeWith(Result.success(false to "RTDB ত্রুটি: ${error.message}"))
                        }
                    }
                }
                ref.addValueEventListener(listener)
                cont.invokeOnCancellation { ref.removeEventListener(listener) }
            }
        } ?: (false to "Realtime Database সংযোগ টাইমআউট হয়েছে")
    }
}
