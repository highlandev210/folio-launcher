package dev.personalspace.launcher.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.personalspace.launcher.data.db.SpaceDatabase
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): SpaceDatabase =
        // The file keeps the app's first name, so existing installs keep their data.
        Room.databaseBuilder(context, SpaceDatabase::class.java, "personal-space.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
}
