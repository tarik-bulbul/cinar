package android.content

import java.io.File

class Varliklar { fun open(ad: String) = File(System.getProperty("varliklar"), ad).inputStream() }
open class Context { val assets = Varliklar() }
