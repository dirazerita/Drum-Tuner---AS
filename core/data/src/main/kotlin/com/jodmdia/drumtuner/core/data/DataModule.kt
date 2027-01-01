package com.jodmdia.drumtuner.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataModule {
    @Binds
    abstract fun kits(impl: RoomKitRepository): KitRepository

    @Binds
    abstract fun rounds(impl: RoomLugRoundRepository): LugRoundRepository

    @Binds
    abstract fun settings(impl: DataStoreSettingsRepository): SettingsRepository

    companion object {
        @Provides
        @Singleton
        fun database(@ApplicationContext context: Context): DrumDatabase =
            Room.databaseBuilder(context, DrumDatabase::class.java, "drums.db").build()

        @Provides
        fun kitDao(database: DrumDatabase): KitDao = database.kits()

        @Provides
        fun roundDao(database: DrumDatabase): LugRoundDao = database.rounds()

        @Provides
        @Singleton
        fun settingsStore(@ApplicationContext context: Context): DataStore<AppSettings> = DataStoreFactory.create(
            serializer = AppSettingsSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { AppSettings() },
            produceFile = { context.dataStoreFile("settings.json") },
        )
    }
}
