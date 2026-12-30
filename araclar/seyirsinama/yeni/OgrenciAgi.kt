package com.tarikbulbul.cinar

import android.content.Context
import com.tarikbulbul.cinar.cekirdek.OgrenciCalistirici

/** Sınamada LiteRT yoktur: ağ açılamaz, öğrenci başla sürer. */
abstract class OgrenciAgi : OgrenciCalistirici { companion object { fun ac(b: Context, isParcacigi: Int = 1): OgrenciAgi? = null } }
