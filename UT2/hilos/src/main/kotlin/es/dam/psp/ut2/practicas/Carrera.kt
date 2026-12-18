package es.dam.psp.ut2.practicas

import kotlin.random.Random

/**
 * Práctica 1 · Carrera de hilos.
 *
 * Apuntes UT-2, apartados 2 (crear, esperar e interrumpir), 3 (estados) y 6.1 (synchronized).
 * Ejecutar: ▶ junto a `main`.
 *
 * Cada corredor es un hilo que avanza entre 1 y 10 metros cada 100-300 ms hasta llegar a 100 m.
 * La Meta registra el orden de llegada. Cuando han llegado 3 corredores (podio), el juez
 * interrumpe a los demás, que deben retirarse indicando cuántos metros llevaban.
 */

const val DISTANCIA = 100
const val PODIO = 3

class Meta {
    private val llegadas = mutableListOf<String>()

    /** Registra la llegada de [nombre] y devuelve su puesto (1, 2, 3...). */
    fun llegar(nombre: String): Int = synchronized(this) {
        llegadas.add(nombre)
        llegadas.size
    }

    /** Número de corredores que han llegado. */
    fun llegados(): Int = synchronized(this) { llegadas.size }

    /** Copia de la lista de llegadas, hecha dentro del cerrojo para que nadie la cambie a la vez. */
    fun clasificacion(): List<String> = synchronized(this) { llegadas.toList() }
}

class Corredor(nombre: String, private val meta: Meta) : Thread(nombre) {
    @Volatile                       // la escribe el corredor y la lee el juez (otro hilo)
    var metros = 0
        private set                 // solo el propio corredor cambia sus metros; el juez los lee

    override fun run() {
        try {
            while (metros < DISTANCIA) {
                sleep(Random.nextLong(100, 301))
                metros = minOf(metros + Random.nextInt(1, 11), DISTANCIA)
            }
            val puesto = meta.llegar(name)
            println("$name llega a la meta en el puesto $puesto")
        } catch (e: InterruptedException) {
            println("$name se retira en $metros m")
        }
    }
}

fun main() {
    val meta = Meta()
    val corredores = listOf("Ana", "Bruno", "Carla", "David", "Elena", "Fran").map { Corredor(it, meta) }

    corredores.forEach { it.start() }

    // El hilo main hace de juez.
    while (true) {
        Thread.sleep(500)
        println(corredores.joinToString("  ") { "${it.name} ${it.metros} m ${it.state}" })
        if (meta.llegados() >= PODIO) {
            corredores.filter { it.isAlive }.forEach { it.interrupt() }
            break
        }
    }

    corredores.forEach { it.join() }
    println("Clasificación:")
    meta.clasificacion().forEachIndexed { i, nombre -> println("${i + 1}. $nombre") }
}
