package org.nullist.finbox.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import org.nullist.finbox.data.AndroidFileSystemGateway
import org.nullist.finbox.data.RoomWatchedDirectoryRepository
import org.nullist.finbox.domain.gateway.FileSystemGateway
import org.nullist.finbox.domain.repository.WatchedDirectoryRepository

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    abstract fun bindRepository(impl: RoomWatchedDirectoryRepository): WatchedDirectoryRepository

    @Binds
    abstract fun bindGateway(impl: AndroidFileSystemGateway): FileSystemGateway
}
