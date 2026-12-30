package com.elakse.cube.core

object Trainer {
    enum class Mode { Random, Every }

    /** Case ids to drill, in order: [reps] random draws, or [reps] shuffled passes over all of them. */
    fun round(ids: List<String>, mode: Mode, reps: Int): List<String> = when {
        ids.isEmpty() -> emptyList()
        mode == Mode.Every -> (1..reps).flatMap { ids.shuffled() }
        else -> List(reps) { ids.random() }
    }

    private val definitions by lazy {
        Json.parse(Trainer::class.java.getResource("/cube/algsets.json")!!.readText())
            .list.associateBy { it["builtin"].text }
    }
    val builtinKeys: Set<String> get() = definitions.keys

    /** Fresh copies of the selected built-in sets, with independent case IDs and stats. */
    fun builtin(keys: Set<String> = builtinKeys): List<AlgSet> {
        return definitions.filterKeys { it in keys }.values.map { set ->
            val groups = set["groups"].list.map { AlgGroup(newId(), it["name"].text) }
            AlgSet(newId(), set["name"].text, groups, set["groups"].list.flatMapIndexed { g, group ->
                group["cases"].list.map { c ->
                    val algs = c["algs"].list.map { CaseAlg(newId(), it.text) }
                    AlgCase(newId(), c["name"].text, groups[g].id, algs.first().id, algs)
                }
            }, set["builtin"].text)
        }
    }

    enum class Rejected { Notation, OtherCase, Repeated }

    /** Checks a new algorithm for a case: it must read as notation and solve that same case. */
    fun reject(case: AlgCase, moves: String): Rejected? {
        val clean = moves.trim().replace(Regex("[()]"), "").replace(Regex("\\s+"), " ")
        if (clean.isEmpty() || !Alg.valid(clean)) return Rejected.Notation
        if (case.algs.any { it.moves == clean }) return Rejected.Repeated
        return if (Alg.solvesCase(clean, Alg.setup(case.favorite.moves)) == null) Rejected.OtherCase else null
    }
}
