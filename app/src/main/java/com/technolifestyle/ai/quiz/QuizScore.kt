package com.technolifestyle.ai.quiz

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "games")
data class PlayedGame(
	@PrimaryKey(autoGenerate = true) val id: Long = 0,
	val topic: String,
	val prize: String,
	val rung: Int,
	val won: Boolean,
	val playedAt: Long
)

@Dao
interface GameDao {
	@Insert
	suspend fun insert(game: PlayedGame)

	@Query("SELECT * FROM games ORDER BY playedAt DESC")
	fun observe(): Flow<List<PlayedGame>>
}

@Database(entities = [PlayedGame::class], version = 1, exportSchema = false)
abstract class QuizDatabase : RoomDatabase() {
	abstract fun games(): GameDao

	companion object {
		@Volatile
		private var instance: QuizDatabase? = null

		fun get(context: Context): QuizDatabase {
			return instance ?: synchronized(this) {
				instance ?: Room.databaseBuilder(
					context.applicationContext,
					QuizDatabase::class.java,
					"crorepati.db"
				).build().also { instance = it }
			}
		}
	}
}
