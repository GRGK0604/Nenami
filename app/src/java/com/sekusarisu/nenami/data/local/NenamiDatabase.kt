package com.sekusarisu.nenami.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.sekusarisu.nenami.data.local.dao.ServerInstanceDao
import com.sekusarisu.nenami.data.local.entity.ServerInstanceEntity

// A separate file keeps credentials from other backends out of automatic login.
@Database(entities = [ServerInstanceEntity::class], version = 1, exportSchema = false)
abstract class NenamiDatabase : RoomDatabase() {
    abstract fun serverInstanceDao(): ServerInstanceDao
}
