package dev.personalspace.launcher.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** An item in Today or Coming up that lives in personal space. */
@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val epochDay: Long,
    val allDay: Boolean = true,
    val startMinute: Int? = null,
    val endMinute: Int? = null,
    val projectId: Long? = null,
    val colour: Int = 0,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String = "",
    val description: String = "",
    val nextStep: String = "",
    val status: String = ProjectStatus.Active.name,
    val dueEpochDay: Long? = null,
    val colour: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

enum class ProjectStatus { Active, Idea, Paused, Shipped }

@Entity(tableName = "feeds")
data class FeedEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val colour: Int = 0,
    val lastChecked: Long? = null,
    val lastError: String? = null,
)

@Entity(
    tableName = "articles",
    indices = [Index(value = ["feedId", "guid"], unique = true), Index("feedId")],
)
data class ArticleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val feedId: Long,
    val guid: String,
    val title: String,
    val link: String,
    val published: Long,
    val read: Boolean = false,
)

/** A subscribed calendar: an .ics address from a provider. */
@Entity(tableName = "calendars")
data class CalendarEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val provider: String,
    val name: String,
    val url: String,
    val lastChecked: Long? = null,
    val lastError: String? = null,
)

@Entity(tableName = "calendar_events", indices = [Index("calendarId")])
data class RemoteEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val calendarId: Long,
    val uid: String,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
)

/** A notification held until the next delivery. */
@Entity(tableName = "held")
data class HeldEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notificationKey: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postedAt: Long,
)

@Dao
interface SpaceDao {
    @Query("SELECT * FROM events ORDER BY epochDay, allDay DESC, startMinute, createdAt")
    fun events(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun event(id: Long): EventEntity?

    @Insert suspend fun insert(event: EventEntity): Long
    @Update suspend fun update(event: EventEntity)
    @Query("DELETE FROM events WHERE id = :id") suspend fun deleteEvent(id: Long)

    @Query("SELECT * FROM notes ORDER BY done, createdAt")
    fun notes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id") suspend fun note(id: Long): NoteEntity?
    @Insert suspend fun insert(note: NoteEntity): Long
    @Update suspend fun update(note: NoteEntity)
    @Query("DELETE FROM notes WHERE id = :id") suspend fun deleteNote(id: Long)

    @Query("SELECT * FROM projects ORDER BY createdAt")
    fun projects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id") suspend fun project(id: Long): ProjectEntity?
    @Insert suspend fun insert(project: ProjectEntity): Long
    @Update suspend fun update(project: ProjectEntity)
    @Query("DELETE FROM projects WHERE id = :id") suspend fun deleteProject(id: Long)
    @Query("UPDATE events SET projectId = NULL WHERE projectId = :id") suspend fun detachProject(id: Long)
}

@Dao
interface FeedDao {
    @Query("SELECT * FROM feeds ORDER BY id") fun feeds(): Flow<List<FeedEntity>>
    @Query("SELECT * FROM feeds ORDER BY id") suspend fun allFeeds(): List<FeedEntity>
    @Query("SELECT * FROM feeds WHERE id = :id") suspend fun feed(id: Long): FeedEntity?
    @Insert suspend fun insert(feed: FeedEntity): Long
    @Update suspend fun update(feed: FeedEntity)

    @Transaction
    suspend fun delete(id: Long) {
        deleteArticles(id)
        deleteFeed(id)
    }

    @Query("DELETE FROM feeds WHERE id = :id") suspend fun deleteFeed(id: Long)
    @Query("DELETE FROM articles WHERE feedId = :id") suspend fun deleteArticles(id: Long)

    @Query("SELECT * FROM articles ORDER BY published DESC") fun articles(): Flow<List<ArticleEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertArticles(articles: List<ArticleEntity>)
    @Query("UPDATE articles SET read = :read WHERE id = :id") suspend fun setRead(id: Long, read: Boolean)

    @Query(
        "DELETE FROM articles WHERE feedId = :feedId AND id NOT IN " +
            "(SELECT id FROM articles WHERE feedId = :feedId ORDER BY published DESC LIMIT :keep)",
    )
    suspend fun trim(feedId: Long, keep: Int)
}

@Dao
interface CalendarDao {
    @Query("SELECT * FROM calendars ORDER BY id") fun calendars(): Flow<List<CalendarEntity>>
    @Query("SELECT * FROM calendars ORDER BY id") suspend fun allCalendars(): List<CalendarEntity>
    @Query("SELECT * FROM calendars WHERE id = :id") suspend fun calendar(id: Long): CalendarEntity?
    @Insert suspend fun insert(calendar: CalendarEntity): Long
    @Update suspend fun update(calendar: CalendarEntity)

    @Transaction
    suspend fun delete(id: Long) {
        clearEvents(id)
        deleteCalendar(id)
    }

    @Query("DELETE FROM calendars WHERE id = :id") suspend fun deleteCalendar(id: Long)
    @Query("SELECT * FROM calendar_events ORDER BY startMillis") fun events(): Flow<List<RemoteEventEntity>>
    @Query("DELETE FROM calendar_events WHERE calendarId = :id") suspend fun clearEvents(id: Long)
    @Insert suspend fun insertEvents(events: List<RemoteEventEntity>)

    @Transaction
    suspend fun replaceEvents(id: Long, events: List<RemoteEventEntity>) {
        clearEvents(id)
        insertEvents(events)
    }
}

@Dao
interface HeldDao {
    @Query("SELECT * FROM held ORDER BY postedAt DESC") fun held(): Flow<List<HeldEntity>>
    @Query("SELECT COUNT(*) FROM held") suspend fun count(): Int
    @Insert suspend fun insert(item: HeldEntity)
    @Query("DELETE FROM held WHERE notificationKey = :key") suspend fun deleteKey(key: String)
    @Query("DELETE FROM held WHERE packageName = :packageName") suspend fun deletePackage(packageName: String)
    @Query("DELETE FROM held") suspend fun clear()
}

@Database(
    entities = [
        EventEntity::class, NoteEntity::class, ProjectEntity::class, FeedEntity::class,
        ArticleEntity::class, CalendarEntity::class, RemoteEventEntity::class, HeldEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SpaceDatabase : RoomDatabase() {
    abstract fun space(): SpaceDao
    abstract fun feeds(): FeedDao
    abstract fun calendars(): CalendarDao
    abstract fun held(): HeldDao
}
