package fr.isahab.shbtv.donnees

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import fr.isahab.shbtv.core.Genre
import fr.isahab.shbtv.core.Titre

data class Entree(val id: Long, val titre: Titre)

data class Reprise(val position: Long, val duree: Long)

data class Compte(val directs: Int = 0, val films: Int = 0, val episodes: Int = 0) {
    val vide get() = directs + films + episodes == 0
}

/**
 * La playlist vit ici et jamais en mémoire. SQLite est utilisé directement, sans Room :
 * trois tables suffisent et l'appli reste plus légère.
 */
class Base(contexte: Context, nom: String? = "shbtv.db") : SQLiteOpenHelper(contexte, nom, null, 1) {

    init {
        setWriteAheadLoggingEnabled(nom != null)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE titre(id INTEGER PRIMARY KEY, cle TEXT NOT NULL, genre INTEGER NOT NULL, nom TEXT NOT NULL,
               cat TEXT NOT NULL, url TEXT NOT NULL, logo TEXT, annee INTEGER, serie TEXT, saison INTEGER, episode INTEGER)""",
        )
        db.execSQL("CREATE INDEX titre_cat ON titre(genre, cat, id)")
        db.execSQL("CREATE INDEX titre_cle ON titre(cle)")
        db.execSQL("CREATE TABLE favori(cle TEXT PRIMARY KEY, quand INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE reprise(cle TEXT PRIMARY KEY, position INTEGER NOT NULL, duree INTEGER NOT NULL, quand INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, ancienne: Int, nouvelle: Int) = Unit

    /**
     * Remplace la playlist d'un bloc. Si [lire] échoue ou ne trouve rien, l'ancienne reste en place.
     */
    fun remplacer(lire: (ajouter: (Titre) -> Unit) -> Int): Int {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        try {
            db.delete("titre", null, null)
            val ajout = db.compileStatement("INSERT INTO titre(cle,genre,nom,cat,url,logo,annee,serie,saison,episode) VALUES(?,?,?,?,?,?,?,?,?,?)")
            val nombre = ajout.use { s ->
                lire { t ->
                    s.clearBindings()
                    s.bindString(1, t.cle)
                    s.bindLong(2, t.genre.ordinal.toLong())
                    s.bindString(3, t.nom)
                    s.bindString(4, t.categorie)
                    s.bindString(5, t.url)
                    t.logo?.let { s.bindString(6, it) }
                    t.annee?.let { s.bindLong(7, it.toLong()) }
                    t.serie?.let { s.bindString(8, it) }
                    t.saison?.let { s.bindLong(9, it.toLong()) }
                    t.episode?.let { s.bindLong(10, it.toLong()) }
                    s.executeInsert()
                }
            }
            if (nombre > 0) db.setTransactionSuccessful()
            return nombre
        } finally {
            db.endTransaction()
        }
    }

    fun compte(): Compte {
        val n = IntArray(Genre.entries.size)
        readableDatabase.rawQuery("SELECT genre, COUNT(*) FROM titre GROUP BY genre", null).use {
            while (it.moveToNext()) n[it.getInt(0)] = it.getInt(1)
        }
        return Compte(n[Genre.DIRECT.ordinal], n[Genre.FILM.ordinal], n[Genre.EPISODE.ordinal])
    }

    fun categories(genre: Genre): List<String> =
        readableDatabase.rawQuery(
            "SELECT cat FROM titre WHERE genre=? GROUP BY cat ORDER BY MIN(id)",
            arrayOf(genre.ordinal.toString()),
        ).use { c -> c.liste { getString(0) } }

    fun nombre(genre: Genre, categorie: String?): Int {
        val (ou, args) = filtre(genre, categorie)
        return readableDatabase.rawQuery("SELECT COUNT(*) FROM titre WHERE $ou", args).use { it.moveToFirst(); it.getInt(0) }
    }

    fun page(genre: Genre, categorie: String?, debut: Int, taille: Int): List<Entree> {
        val (ou, args) = filtre(genre, categorie)
        return readableDatabase.rawQuery("SELECT $COLONNES FROM titre WHERE $ou ORDER BY id LIMIT $taille OFFSET $debut", args)
            .use { c -> c.liste { entree() } }
    }

    /** Place de ce titre dans sa catégorie, à partir de 0. */
    fun rang(entree: Entree): Int {
        val (ou, args) = filtre(entree.titre.genre, entree.titre.categorie)
        return readableDatabase.rawQuery("SELECT COUNT(*) FROM titre WHERE $ou AND id<${entree.id}", args).use { it.moveToFirst(); it.getInt(0) }
    }

    /** Chaîne suivante ([sens] = 1) ou précédente (-1), en boucle dans la même catégorie. */
    fun voisine(entree: Entree, sens: Int): Entree? {
        val (ou, args) = filtre(entree.titre.genre, entree.titre.categorie)
        val ordre = if (sens > 0) "ASC" else "DESC"
        val signe = if (sens > 0) ">" else "<"
        fun premier(sql: String) =
            readableDatabase.rawQuery("SELECT $COLONNES FROM titre WHERE $ou $sql ORDER BY id $ordre LIMIT 1", args)
                .use { c -> c.liste { entree() }.firstOrNull() }
        return premier("AND id $signe ${entree.id}") ?: premier("")
    }

    fun parCle(cle: String): Entree? =
        readableDatabase.rawQuery("SELECT $COLONNES FROM titre WHERE cle=? LIMIT 1", arrayOf(cle))
            .use { c -> c.liste { entree() }.firstOrNull() }

    fun estFavori(cle: String): Boolean =
        readableDatabase.rawQuery("SELECT 1 FROM favori WHERE cle=?", arrayOf(cle)).use { it.moveToFirst() }

    /** @return le nouvel état */
    fun basculerFavori(cle: String): Boolean {
        if (writableDatabase.delete("favori", "cle=?", arrayOf(cle)) > 0) return false
        writableDatabase.insert("favori", null, ContentValues().apply {
            put("cle", cle)
            put("quand", System.currentTimeMillis())
        })
        return true
    }

    fun favoris(genre: Genre, limite: Int = 30): List<Entree> =
        readableDatabase.rawQuery(
            "SELECT $COLONNES_T FROM favori f JOIN titre t ON t.cle=f.cle WHERE t.genre=? GROUP BY t.cle ORDER BY f.quand DESC LIMIT $limite",
            arrayOf(genre.ordinal.toString()),
        ).use { c -> c.liste { entree() } }

    fun reprise(cle: String): Reprise? =
        readableDatabase.rawQuery("SELECT position, duree FROM reprise WHERE cle=?", arrayOf(cle))
            .use { if (it.moveToFirst()) Reprise(it.getLong(0), it.getLong(1)) else null }

    /** Garde la position ; un film presque fini sort de la liste. */
    fun noter(cle: String, position: Long, duree: Long) {
        if (duree <= 0) return
        if (position < 20_000 || position > duree * 93 / 100) {
            writableDatabase.delete("reprise", "cle=?", arrayOf(cle))
            return
        }
        writableDatabase.replace("reprise", null, ContentValues().apply {
            put("cle", cle)
            put("position", position)
            put("duree", duree)
            put("quand", System.currentTimeMillis())
        })
    }

    fun aReprendre(limite: Int = 12): List<Pair<Entree, Reprise>> =
        readableDatabase.rawQuery(
            "SELECT $COLONNES_T, r.position, r.duree FROM reprise r JOIN titre t ON t.cle=r.cle GROUP BY t.cle ORDER BY r.quand DESC LIMIT $limite",
            null,
        ).use { c -> c.liste { entree() to Reprise(getLong(11), getLong(12)) } }

    private fun filtre(genre: Genre, categorie: String?): Pair<String, Array<String>> =
        if (categorie == null) "genre=?" to arrayOf(genre.ordinal.toString())
        else "genre=? AND cat=?" to arrayOf(genre.ordinal.toString(), categorie)

    private inline fun <T> Cursor.liste(lire: Cursor.() -> T): List<T> = buildList(count) { while (moveToNext()) add(lire()) }

    private fun Cursor.entier(i: Int) = if (isNull(i)) null else getInt(i)

    private fun Cursor.entree() = Entree(
        id = getLong(0),
        titre = Titre(
            cle = getString(1), genre = Genre.entries[getInt(2)], nom = getString(3), categorie = getString(4), url = getString(5),
            logo = getString(6), annee = entier(7), serie = getString(8), saison = entier(9), episode = entier(10),
        ),
    )

    private companion object {
        const val COLONNES = "id,cle,genre,nom,cat,url,logo,annee,serie,saison,episode"
        const val COLONNES_T = "t.id,t.cle,t.genre,t.nom,t.cat,t.url,t.logo,t.annee,t.serie,t.saison,t.episode"
    }
}
