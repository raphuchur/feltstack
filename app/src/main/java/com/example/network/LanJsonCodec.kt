package com.example.network

import com.example.domain.model.DiscoveredTable
import com.example.domain.model.GameState
import com.example.domain.model.LanMessage
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object LanJsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val messageAdapter = moshi.adapter(LanMessage::class.java)
    private val beaconAdapter = moshi.adapter(DiscoveredTable::class.java)
    private val stateAdapter = moshi.adapter(GameState::class.java)

    fun encodeMessage(message: LanMessage): String = messageAdapter.toJson(message)

    fun decodeMessage(json: String): LanMessage? = runCatching {
        messageAdapter.fromJson(json)
    }.getOrNull()

    fun encodeBeacon(table: DiscoveredTable): String = beaconAdapter.toJson(table)

    fun decodeBeacon(json: String): DiscoveredTable? = runCatching {
        beaconAdapter.fromJson(json)
    }.getOrNull()

    fun encodeGameState(state: GameState): String = stateAdapter.toJson(state)

    fun decodeGameState(json: String): GameState? = runCatching {
        stateAdapter.fromJson(json)
    }.getOrNull()
}
