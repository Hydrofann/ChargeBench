package dev.chargebench.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import dev.chargebench.core.Accumulator
import dev.chargebench.core.Csv
import dev.chargebench.core.Drain
import dev.chargebench.core.Metrics
import dev.chargebench.core.Reading
import dev.chargebench.core.Session
import dev.chargebench.core.Source
import dev.chargebench.core.Status
import java.io.Writer

/** App-private data. Every checkpoint commits raw samples and their summary atomically. */
class SessionStore(context: Context) : SQLiteOpenHelper(context, "chargebench.db", null, 1) {
    init { setWriteAheadLoggingEnabled(true) }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT, model TEXT NOT NULL, start INTEGER NOT NULL,
                state TEXT NOT NULL, duration INTEGER, count INTEGER, average REAL, min_temp REAL,
                max_temp REAL, start_pct REAL, end_pct REAL,
                lit_ms INTEGER, lit_unplugged INTEGER, lit_pct REAL, lit_mah REAL, lit_est INTEGER,
                dark_ms INTEGER, dark_unplugged INTEGER, dark_pct REAL, dark_mah REAL, dark_est INTEGER
            )""",
        )
        db.execSQL(
            """CREATE TABLE samples (
                session INTEGER NOT NULL REFERENCES sessions(id) ON DELETE CASCADE,
                seq INTEGER NOT NULL, time_ms INTEGER NOT NULL, elapsed_ms INTEGER NOT NULL,
                screen INTEGER NOT NULL, level REAL, mv INTEGER, ua INTEGER, temp INTEGER,
                uah INTEGER, source TEXT NOT NULL, status TEXT NOT NULL,
                PRIMARY KEY (session, seq)
            ) WITHOUT ROWID""",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("No upgrade path from schema $oldVersion to $newVersion")
    }

    /** Only called at process startup or after the recorder has been stopped by an error. */
    fun recover() {
        writableDatabase.execSQL("UPDATE sessions SET state='interrupted' WHERE state='recording'")
    }

    fun start(model: String, first: Reading): ActiveSession {
        val active = ActiveSession(model, first.timeMs, first.elapsedMs)
        active.add(first)
        writableDatabase.transaction {
            active.id = insertOrThrow("sessions", null, ContentValues().apply {
                put("model", model)
                put("start", first.timeMs)
                put("state", "recording")
            })
            writeCheckpoint(active, "recording")
        }
        active.pending.clear()
        return active
    }

    fun checkpoint(active: ActiveSession, finish: Boolean = false) {
        writableDatabase.transaction { writeCheckpoint(active, if (finish) "saved" else "recording") }
        active.pending.clear()
    }

    private fun SQLiteDatabase.writeCheckpoint(active: ActiveSession, state: String) {
        val metrics = active.stats.metrics()
        var seq = metrics.count - active.pending.size
        for (sample in active.pending) {
            insertOrThrow("samples", null, ContentValues().apply {
                put("session", active.id)
                put("seq", seq++)
                put("time_ms", sample.timeMs)
                put("elapsed_ms", sample.elapsedMs)
                put("screen", sample.screenOn)
                put("level", sample.levelPct)
                put("mv", sample.voltageMv)
                put("ua", sample.currentUa)
                put("temp", sample.tempDeciC)
                put("uah", sample.chargeUah)
                put("source", sample.source.name)
                put("status", sample.status.name)
            })
        }
        val values = ContentValues().apply {
            put("state", state)
            put("duration", metrics.durationMs)
            put("count", metrics.count)
            put("average", metrics.averageWatts)
            put("min_temp", metrics.minTempC)
            put("max_temp", metrics.maxTempC)
            put("start_pct", metrics.startPct)
            put("end_pct", metrics.endPct)
            putDrain("lit", metrics.screenOn)
            putDrain("dark", metrics.screenOff)
        }
        check(update("sessions", values, "id=?", arrayOf(active.id.toString())) == 1)
    }

    fun saved(): List<Session> {
        val result = mutableListOf<Session>()
        readableDatabase.rawQuery("SELECT * FROM sessions WHERE state!='recording' ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) {
                result += Session(
                    c.long("id"), c.string("model"), c.long("start"),
                    Metrics(
                        c.long("duration"), c.long("count"), c.number("average"), c.number("min_temp"),
                        c.number("max_temp"), c.number("start_pct"), c.number("end_pct"),
                        c.drain("lit"), c.drain("dark"),
                    ),
                    interrupted = c.string("state") == "interrupted",
                )
            }
        }
        return result
    }

    /** The cursor and writer stream rows. No complete recording is materialized in memory. */
    fun export(session: Session, writer: Writer) {
        val csv = Csv(writer, session)
        readableDatabase.rawQuery(
            "SELECT * FROM samples WHERE session=? ORDER BY seq", arrayOf(session.id.toString()),
        ).use { c ->
            check(c.moveToFirst()) { "Session no longer available" }
            do {
                csv.row(Reading(
                    c.long("time_ms"), c.long("elapsed_ms"), c.long("screen") == 1L,
                    c.number("level"), c.integer("mv"), c.integer("ua"), c.integer("temp"),
                    c.integer("uah"), Source.valueOf(c.string("source")), Status.valueOf(c.string("status")),
                ))
            } while (c.moveToNext())
        }
    }

    fun delete(id: Long) {
        writableDatabase.delete("sessions", "id=? AND state!='recording'", arrayOf(id.toString()))
    }
}

class ActiveSession(val model: String, val start: Long, private val base: Long) {
    var id: Long = -1
        internal set
    internal val pending = ArrayList<Reading>(10)
    internal val stats = Accumulator()

    fun add(sample: Reading) {
        val relative = sample.copy(elapsedMs = sample.elapsedMs - base)
        stats.add(relative)
        pending += relative
    }

    fun summary() = Session(id, model, start, stats.metrics())
}

private inline fun SQLiteDatabase.transaction(block: SQLiteDatabase.() -> Unit) {
    beginTransactionNonExclusive()
    try {
        block()
        setTransactionSuccessful()
    } finally {
        endTransaction()
    }
}

private fun ContentValues.putDrain(prefix: String, drain: Drain) {
    put("${prefix}_ms", drain.durationMs)
    put("${prefix}_unplugged", drain.unpluggedMs)
    put("${prefix}_pct", drain.percentPerHour)
    put("${prefix}_mah", drain.mahPerHour)
    put("${prefix}_est", drain.estimated)
}

private fun Cursor.drain(prefix: String) = Drain(
    long("${prefix}_ms"), long("${prefix}_unplugged"), number("${prefix}_pct"),
    number("${prefix}_mah"), long("${prefix}_est") == 1L,
)
private fun Cursor.long(name: String) = getLong(getColumnIndexOrThrow(name))
private fun Cursor.string(name: String): String = getString(getColumnIndexOrThrow(name))
private fun Cursor.integer(name: String): Int? = getColumnIndexOrThrow(name).let { if (isNull(it)) null else getInt(it) }
private fun Cursor.number(name: String): Double? = getColumnIndexOrThrow(name).let { if (isNull(it)) null else getDouble(it) }
