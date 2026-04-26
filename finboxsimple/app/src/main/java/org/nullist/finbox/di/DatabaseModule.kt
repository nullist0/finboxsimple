package org.nullist.finbox.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import org.nullist.finbox.data.room.FinboxDatabase
import org.nullist.finbox.data.room.WatchedDirectoryDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FinboxDatabase =
        Room.databaseBuilder(context, FinboxDatabase::class.java, "finbox.db").build()

    @Provides
    fun provideDao(db: FinboxDatabase): WatchedDirectoryDao = db.watchedDirectoryDao()
}
