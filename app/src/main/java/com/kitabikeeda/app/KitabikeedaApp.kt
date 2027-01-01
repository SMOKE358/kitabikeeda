package com.kitabikeeda.app

import android.app.Application
import com.kitabikeeda.app.data.BookRepository

class KitabikeedaApp : Application() {
    val repository: BookRepository by lazy { BookRepository(this) }
}
