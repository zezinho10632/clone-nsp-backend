package com.nsp.dashboard.xray.domain

import com.nsp.dashboard.shared.domain.SameName
import com.nsp.dashboard.xray.domain.XrayNumbers.indicators
import com.nsp.dashboard.xray.domain.XrayNumbers.bases
import com.nsp.dashboard.xray.domain.XrayNumbers.months
import com.nsp.dashboard.xray.domain.XrayNumbers.severities
import com.nsp.dashboard.xray.domain.XrayNumbers.dimensions
import com.nsp.dashboard.xray.domain.XrayNumbers.mean
import com.nsp.dashboard.xray.domain.XrayNumbers.mes
import com.nsp.dashboard.xray.domain.XrayNumbers.ym
import com.nsp.dashboard.xray.domain.XrayNumbers.pct
import com.nsp.dashboard.xray.domain.XrayNumbers.pts
import com.nsp.dashboard.xray.domain.XrayNumbers.number
import com.nsp.dashboard.xray.domain.XrayNumbers.norm
import com.nsp.dashboard.xray.domain.XrayNumbers.r1
import com.nsp.dashboard.xray.domain.XrayNumbers.lc
import com.nsp.dashboard.xray.domain.XrayNumbers.compare
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sign

/** Porte de analyze de xray-core.js. Ordem, limiares e textos são parte do contrato. */
object XrayAnalyzer {
    private data class Block(val key: String, val label: String, val fields: List<Pair<String, String>>, val pct: Boolean = false, val dist: List<String> = emptyList())
    private val blocks = listOf(
        Block("compliance", "Conformidade", indicators.map { it.first to it.second }, true),
        Block("fall_risk", "Risco de queda", listOf("avaliado_adm" to "Avaliado na admissão", "alto" to "Alto", "medio" to "Médio", "baixo" to "Baixo"), true, listOf("alto", "medio", "baixo")),
        Block("lp_risk", "Risco de LP", listOf("avaliado_adm" to "Avaliado na admissão", "muito_alto" to "Muito alto", "alto" to "Alto", "moderado" to "Moderado", "medio" to "Médio", "baixo" to "Baixo", "sem_risco" to "Sem risco"), true, listOf("muito_alto", "alto", "moderado", "medio", "baixo", "sem_risco")),
        Block("notif_total", "Notificações", listOf("qty" to "Total do mês")))
    private data class Point(val m: Int, val v: Double)
    private data class Performance(val s: XraySector, val f: String, val label: String, val target: Int, val last: Point, val status: String, var score: Double = 0.0, val reasons: MutableList<String> = mutableListOf())
    private data class Persistent(val label: String, val target: Int, val below: Int, val of: Int, val avg: Double?, val allBelow: Boolean, val last: Double)

    fun analyze(d: XrayData, scope: XrayScope): XrayAnalysis {
        val (year, from, to, only) = scope
        fun key(s: String, y: Int, m: Int) = "$s|$y|$m"
        fun idx(rows: List<XrayRow>) = rows.associateBy { key(it.sectorId, it.year, it.month) }
        val tables = linkedMapOf("compliance" to idx(d.compliance), "fall_risk" to idx(d.fallRisk), "lp_risk" to idx(d.lpRisk), "notif_total" to idx(d.notifTotal))
        val naIndex = idx(d.notifAuto); val aeIndex = idx(d.adverseEvents)
        val items = d.notifItems.groupBy { key(it.sectorId, it.year, it.month) }.mapValues { (_, values) -> bases.keys.associateWith { kind -> values.filter { it.kind == kind }.sumOf { it.qty } } }
        val names = d.sectors.associate { it.id to it.name }
        val all = (from..to).toList()
        fun anyRow(s: String, y: Int, ms: List<Int>) = ms.any { m -> tables.values.any { key(s, y, m) in it } }
        val reporting = d.sectors.count { s -> all.any { m -> listOf("compliance", "notif_total").any { key(s.id, year, m) in tables.getValue(it) } } }
        val ms = all.filter { m -> val c = d.sectors.count { anyRow(it.id, year, listOf(m)) }; c > 0 && c >= maxOf(1, ceil(reporting * 0.3).toInt()) }
        val scoped = d.sectors.filter { only == null || it.id == only }
        val active = scoped.filter { anyRow(it.id, year, ms) }
        val silent = scoped.filter { !anyRow(it.id, year, ms) && anyRow(it.id, year - 1, all) }
        val out = XrayAnalysis(scope, ms, all.filter { it !in ms }, XrayUnits(active.size, silent.size, scoped.count { it !in active && it !in silent }, active.map { it.name }))
        if (ms.isEmpty()) return out
        val findings = mutableListOf<XrayFinding>()
        fun add(dimension: String, code: String, severity: String, sid: String?, indicator: String?, period: String?, fp: String, title: String, detail: String, evidence: XrayEvidence) {
            findings += XrayFinding(dimension, code, severity, fp, title, detail, sid, names[sid], indicator, period, evidence)
        }
        fun ev(cols: List<String>, rows: List<List<String>>, mark: List<Boolean>? = null) = XrayEvidence(cols, rows, mark)
        for (s in silent) add("consistencia", "UNIDADE_SEM_DADOS", "media", s.id, null, "$year", "UNIDADE_SEM_DADOS|${s.id}|$year",
            "Unidade sem nenhum lançamento no período", "A unidade tinha dados no mesmo período de ${year - 1}, mas nada foi lançado em $year. Confirme se a unidade ainda funciona ou se a planilha não foi carregada.",
            ev(listOf("Ano", "Meses com lançamento"), listOf(listOf("${year - 1}", all.filter { anyRow(s.id, year - 1, listOf(it)) }.joinToString(", ") { months[it - 1] }.ifEmpty { "—" }), listOf("$year", "nenhum"))))
        var expected = 0; var filled = 0
        for (s in active) {
            val blank = ms.filter { m -> tables.values.all { key(s.id, year, m) !in it } }
            if (blank.isNotEmpty()) add("consistencia", "MES_SEM_LANCAMENTO", if (blank.size >= 2) "alta" else "media", s.id, "Todos os indicadores", blank.joinToString(", ") { months[it - 1] }, "MES_SEM_LANCAMENTO|${s.id}|$year",
                if (blank.size == 1) "${mes(blank[0], year)} sem nenhum lançamento" else "${blank.size} meses sem nenhum lançamento",
                "Nenhum indicador da unidade foi lançado em ${blank.joinToString(", ") { mes(it, year) }}, enquanto o hospital já tem dados ${if (blank.size == 1) "desse mês" else "desses meses"}.",
                ev(listOf("Mês", "Conformidade", "Risco de queda", "Risco de LP", "Notificações"), ms.map { m -> listOf(mes(m, year)) + blocks.map { if (key(s.id, year, m) in tables.getValue(it.key)) "lançado" else "—" } }, ms.map { it in blank }))
            for (b in blocks) {
                val table = tables.getValue(b.key)
                val present = ms.filter { key(s.id, year, it) in table }
                val missing = ms.filter { it !in present && it !in blank }
                expected += (ms.size - blank.size) * b.fields.size
                if (missing.isNotEmpty()) {
                    val whole = present.isEmpty(); val ref = ms.filter { it !in blank }
                    add("consistencia", "SEM_DADOS", if (whole || missing.size >= 3) "alta" else "media", s.id, b.label, missing.joinToString(", ") { months[it - 1] }, "SEM_DADOS|${s.id}|${b.key}|$year",
                        if (whole) "${b.label}: nenhum lançamento no período" else "${b.label} sem dados em ${missing.size} ${if (missing.size == 1) "mês" else "meses"}",
                        if (whole) "A unidade tem outros lançamentos no período, mas nenhum de ${b.label.lowercase()}." else "Faltam os meses ${missing.joinToString(", ") { mes(it, year) }}, enquanto os outros meses do período têm lançamento.",
                        ev(listOf("Mês", "Situação"), ref.map { listOf(mes(it, year), if (it in present) "lançado" else "sem lançamento") }, ref.map { it !in present }))
                }
                val empty = linkedMapOf<String, MutableList<Int>>()
                for (m in present) {
                    val row = table.getValue(key(s.id, year, m)).values
                    for ((f, label) in b.fields) {
                        val v = row[f]
                        if (v == null) { empty.getOrPut(f) { mutableListOf() }.add(m); continue }
                        filled++
                        if (b.pct && (v < 0 || v > 100)) add("consistencia", "FORA_DA_FAIXA", "critica", s.id, "${b.label} · $label", mes(m, year), "FORA_DA_FAIXA|${s.id}|${b.key}.$f|${ym(year, m)}",
                            "Percentual impossível: ${pct(v)}", "$label (${b.label.lowercase()}) foi lançado com ${pct(v)} em ${mes(m, year)}. Um percentual precisa estar entre 0% e 100%.",
                            ev(listOf("Campo", "Mês", "Valor lançado", "Faixa válida"), listOf(listOf(label, mes(m, year), pct(v), "0% a 100%")), listOf(true)))
                    }
                    if (b.dist.isNotEmpty() && b.dist.any { row[it] != null }) {
                        val sum = b.dist.sumOf { row[it] ?: 0.0 }
                        if (abs(sum - 100) > 1.5) add("consistencia", "SOMA_DIFERENTE", "alta", s.id, b.label, mes(m, year), "SOMA_DIFERENTE|${s.id}|${b.key}|${ym(year, m)}",
                            "Níveis de risco somam ${pct(sum)}", "Os níveis de ${b.label.lowercase()} de ${mes(m, year)} somam ${pct(sum)}; a distribuição precisa fechar em 100%. Diferença de ${pts(sum - 100)}.",
                            ev(listOf("Nível", "Percentual"), b.dist.map { f -> listOf(b.fields.first { it.first == f }.second, pct(row[f])) } + listOf(listOf("Soma", pct(sum))), b.dist.map { false } + true))
                    }
                }
                for ((f, emptyMonths) in empty) {
                    val label = b.fields.first { it.first == f }.second
                    val never = emptyMonths.size == present.size && present.size > 1
                    val code = if (never) "CAMPO_NUNCA_PREENCHIDO" else "CAMPO_VAZIO"
                    add("consistencia", code, if (never) "baixa" else "media", s.id, "${b.label} · $label", emptyMonths.joinToString(", ") { months[it - 1] }, "$code|${s.id}|${b.key}.$f|$year",
                        if (never) "$label nunca preenchido" else "$label vazio em ${emptyMonths.size} ${if (emptyMonths.size == 1) "mês" else "meses"}",
                        if (never) "O campo \"$label\" (${b.label.lowercase()}) ficou vazio em todos os meses. Confirme se o indicador não se aplica à unidade." else "O mês foi lançado, mas o campo \"$label\" (${b.label.lowercase()}) ficou vazio em ${emptyMonths.joinToString(", ") { mes(it, year) }}.",
                        ev(listOf("Mês", label), present.map { listOf(mes(it, year), if (it in emptyMonths) "vazio" else "preenchido") }, present.map { it in emptyMonths }))
                }
            }
            for (m in ms) {
                val k = key(s.id, year, m)
                val totalRow = tables.getValue("notif_total")[k]; val it = items[k]; val na = naIndex[k]?.values; val ae = aeIndex[k]?.values
                val total = totalRow?.let { it.values["qty"] ?: 0.0 }
                if (it != null && total == null) add("consistencia", "SEM_TOTAL", "alta", s.id, "Notificações", mes(m, year), "SEM_TOTAL|${s.id}|${ym(year, m)}",
                    "Notificações detalhadas sem o total do mês", "Há notificações por classificação, descrição e categoria em ${mes(m, year)}, mas o total do mês não foi lançado.", ev(listOf("Base", "Soma lançada"), bases.map { (b, label) -> listOf(label, number(it[b])) }))
                if (total != null && (it != null || total > 0)) {
                    data class Sum(val b: String, val sum: Double, val diff: Double)
                    val rows = bases.keys.map { b -> val sum = it?.get(b) ?: 0.0; Sum(b, sum, sum - total) }
                    val off = rows.filter { it.diff != 0.0 }
                    if (off.isNotEmpty()) {
                        val worst = off.sortedByDescending { abs(it.diff) }.first(); val big = abs(worst.diff) >= maxOf(5.0, total * 0.2)
                        val same = off.size == 3 && rows.all { it.sum == rows[0].sum }
                        add("consistencia", if (total == 0.0) "DENOMINADOR_ZERO" else "NOTIFICACOES_NAO_BATEM", if (total == 0.0) "critica" else if (big) "alta" else "media", s.id, "Notificações", mes(m, year), "NOTIFICACOES|${s.id}|${ym(year, m)}",
                            if (total == 0.0) "Total do mês é zero, mas há ${number(worst.sum)} notificações detalhadas" else if (same) "Notificações não batem: total ${number(total)}, detalhado ${number(worst.sum)}" else "Notificações não batem: total ${number(total)}, ${bases.getValue(worst.b).lowercase()} ${number(worst.sum)}",
                            if (total == 0.0) "O total de ${mes(m, year)} foi lançado como zero, mas as bases detalhadas têm notificações. O total é o denominador dos percentuais de notificação." else "A unidade registrou ${number(total)} notificações em ${mes(m, year)}, mas ${if (same) "os dados detalhados totalizam" else "a soma por ${bases.getValue(worst.b).lowercase()} dá"} ${number(worst.sum)}: diferença de ${number(abs(worst.diff))} ${if (abs(worst.diff) == 1.0) "notificação" else "notificações"} para conferência${if (off.size > 1) " (${off.size} de 3 bases divergem)" else ""}.",
                            ev(listOf("Base", "Soma lançada", "Total do mês", "Diferença"), rows.map { listOf(bases.getValue(it.b), number(it.sum), number(total), (if (it.diff > 0) "+" else "") + number(it.diff)) }, rows.map { it.diff != 0.0 }))
                    }
                }
                if (na != null && total != null) {
                    val q = na["qty"] ?: 0.0; val p = na["pct"] ?: 0.0
                    if (total == 0.0 && (q > 0 || p > 0)) add("consistencia", "DENOMINADOR_ZERO", "critica", s.id, "Auto-notificação", mes(m, year), "AUTO_ZERO|${s.id}|${ym(year, m)}",
                        "Auto-notificação com total zero", "Foram lançadas ${number(q)} auto-notificações (${pct(p)}) em ${mes(m, year)}, mas o total do mês é zero: o percentual não tem denominador.", ev(listOf("Campo", "Valor"), listOf(listOf("Total do mês", "0"), listOf("Auto-notificações", number(q)), listOf("Percentual informado", pct(p))), listOf(true, false, false)))
                    else if (q > total) add("consistencia", "AUTO_MAIOR_QUE_TOTAL", "critica", s.id, "Auto-notificação", mes(m, year), "AUTO_MAIOR|${s.id}|${ym(year, m)}",
                        "Auto-notificações (${number(q)}) maiores que o total (${number(total)})", "Em ${mes(m, year)} as auto-notificações passam do total de notificações do mês, o que é impossível.", ev(listOf("Campo", "Valor"), listOf(listOf("Total do mês", number(total)), listOf("Auto-notificações", number(q))), listOf(false, true)))
                    else if (total > 0) {
                        val calc = q / total * 100
                        if (abs(calc - p) > 1.5) add("consistencia", "PERCENTUAL_DIVERGENTE", "alta", s.id, "Auto-notificação", mes(m, year), "AUTO_PCT|${s.id}|${ym(year, m)}",
                            "Percentual informado ${pct(p)}, calculado ${pct(calc)}", "O percentual de auto-notificação de ${mes(m, year)} não corresponde aos valores: ${number(q)} de ${number(total)} notificações dão ${pct(calc)}, mas foi lançado ${pct(p)} (diferença de ${pts(p - calc)}).",
                            ev(listOf("Campo", "Valor"), listOf(listOf("Total do mês", number(total)), listOf("Auto-notificações", number(q)), listOf("Percentual calculado", pct(calc)), listOf("Percentual informado", pct(p))), listOf(false, false, false, true)))
                    }
                }
                if (ae != null && total != null && (ae["notifications"] ?: 0.0) > total) add("consistencia", "EVENTO_MAIOR_QUE_TOTAL", "media", s.id, "Eventos adversos", mes(m, year), "EVENTO_MAIOR|${s.id}|${ym(year, m)}",
                    "Notificações de evento adverso (${number(ae["notifications"])}) acima do total (${number(total)})", "As notificações de evento adverso de ${mes(m, year)} são parte do total do mês e não podem passar dele.", ev(listOf("Campo", "Valor"), listOf(listOf("Total de notificações do mês", number(total)), listOf("Notificações de evento adverso", number(ae["notifications"])), listOf("Casos de evento adverso", number(ae["cases"]))), listOf(false, true, false)))
            }
            val compliance = tables.getValue("compliance")
            for (i in 1 until ms.size) {
                val a = compliance[key(s.id, year, ms[i - 1])]?.values ?: continue
                val b = compliance[key(s.id, year, ms[i])]?.values ?: continue
                if (ms[i] != ms[i - 1] + 1) continue
                val same = indicators.count { (f) -> a[f] != null && a[f] == b[f] }; val known = indicators.count { (f) -> a[f] != null && b[f] != null }
                if (known >= 4 && same == known) add("consistencia", "MES_REPETIDO", "media", s.id, "Conformidade", mes(ms[i], year), "MES_REPETIDO|${s.id}|${ym(year, ms[i])}",
                    "${mes(ms[i], year)} igual a ${mes(ms[i - 1], year)}", "Os $known indicadores de conformidade de ${mes(ms[i], year)} são idênticos aos do mês anterior. Pode ser o mesmo mês lançado duas vezes.", ev(listOf("Indicador", mes(ms[i - 1], year), mes(ms[i], year)), indicators.map { (f, l) -> listOf(l, pct(a[f]), pct(b[f])) }))
            }
            for ((f, label) in indicators) {
                val v = ms.map { compliance[key(s.id, year, it)]?.values?.get(f) }
                for (i in 1 until v.size - 1) {
                    val p = v[i - 1] ?: continue; val c = v[i] ?: continue; val x = v[i + 1] ?: continue
                    if (abs(c - p) >= 35 && abs(c - x) >= 35 && sign(c - p) == sign(c - x)) add("consistencia", "POSSIVEL_ERRO_DIGITACAO", "alta", s.id, label, mes(ms[i], year), "PICO|${s.id}|$f|${ym(year, ms[i])}",
                        "Valor fora do padrão: ${pct(c)} entre ${pct(p)} e ${pct(x)}", "$label em ${mes(ms[i], year)} destoa dos meses vizinhos em mais de 35 pontos e volta ao padrão no mês seguinte. Confira se não houve erro de digitação.", ev(listOf("Mês", label), listOf(listOf(mes(ms[i - 1], year), pct(p)), listOf(mes(ms[i], year), pct(c)), listOf(mes(ms[i + 1], year), pct(x))), listOf(false, true, false)))
                }
            }
        }
        for ((kind, label) in bases) for (g in d.names[kind].orEmpty().groupBy { SameName.key(it.name) }.values) {
            if (g.size < 2) continue
            fun uses(id: String) = d.notifItems.filter { it.kind == kind && it.refId == id && it.year == year && it.month in from..to && (only == null || it.sectorId == only) }.sumOf { it.qty }
            add("consistencia", "CADASTRO_DUPLICADO", "media", null, label, "$year", "CADASTRO_DUPLICADO|$kind|${norm(g[0].name)}", "$label duplicada: \"${g[0].name}\"",
                "${g.size} cadastros de ${label.lowercase()} têm o mesmo nome escrito de formas diferentes. As notificações ficam divididas e os rankings perdem precisão. ${if (kind == "description") "Em Tratar, escolha a grafia certa e clique em Unificar." else "Unifique em Cadastros Gerais."}", ev(listOf("Cadastro", "Notificações no período"), g.map { listOf("\"${it.name}\"", number(uses(it.id))) }))
        }
        fun value(s: String, f: String, m: Int, y: Int = year) = tables.getValue("compliance")[key(s, y, m)]?.values?.get(f)
        val hospMean = indicators.associate { (f) -> f to mean(d.sectors.flatMap { s -> ms.map { value(s.id, f, it) } }) }
        val panorama = mutableListOf<XrayPanorama>(); val perf = mutableListOf<Performance>()
        var cells = 0; var inTarget = 0
        for (s in active) {
            val rowCells = linkedMapOf<String, XrayCell>(); var below = 0; var known = 0; var lastM: Int? = null
            val persist = mutableListOf<Persistent>()
            for ((f, label, target) in indicators) {
                val v = ms.map { value(s.id, f, it) }
                val points = ms.mapNotNull { m -> value(s.id, f, m)?.let { Point(m, it) } }
                if (points.isEmpty()) continue
                val last = points.last(); val prev = points.getOrNull(points.size - 2)
                val avg = mean(v); val avgPrev = mean(ms.map { value(s.id, f, it, year - 1) })
                val status = if (last.v >= target) "ok" else if (last.v >= target - 10) "perto" else "longe"
                rowCells[f] = XrayCell(r1(last.v)!!, last.m, r1(avg), status, prev?.let { r1(last.v - it.v) })
                cells++; known++; if (status == "ok") inTarget++ else below++
                lastM = maxOf(lastM ?: 0, last.m)
                val belowMonths = points.filter { it.v < target }; val last4 = points.takeLast(4)
                val p = Performance(s, f, label, target, last, status); perf += p
                val evidence = ev(listOf("Mês", "Valor", "Meta", "Situação"), points.map { listOf(mes(it.m, year), pct(it.v), "$target%", if (it.v >= target) "na meta" else "abaixo") }, points.map { it.v < target })
                if (prev != null && last.v - prev.v <= -10) {
                    add("desempenho", "QUEDA", if (last.v < target - 10 || last.v - prev.v <= -15) "alta" else "media", s.id, label, mes(last.m, year), "QUEDA|${s.id}|$f|${ym(year, last.m)}",
                        "$label caiu de ${pct(prev.v)} para ${pct(last.v)}", "Queda de ${pts(last.v - prev.v)} de ${mes(prev.m, year)} para ${mes(last.m, year)}${if (last.v < target) ", ficando abaixo da meta de $target%" else ""}. Indicador destacado para investigação.", evidence)
                    p.score += 15; p.reasons += "caiu ${pts(last.v - prev.v)} no último mês"
                } else if (prev != null && last.v - prev.v >= 15) add("desempenho", "MELHORA", "positivo", s.id, label, mes(last.m, year), "MELHORA|${s.id}|$f|${ym(year, last.m)}",
                    "$label subiu de ${pct(prev.v)} para ${pct(last.v)}", "Melhora de ${pts(last.v - prev.v)} de ${mes(prev.m, year)} para ${mes(last.m, year)}${if (last.v >= target) ", agora na meta" else ""}. Vale entender o que mudou para manter.", evidence)
                if (avg != null && avgPrev != null && ms.count { value(s.id, f, it, year - 1) != null } >= 2) {
                    val delta = avg - avgPrev
                    val yearEvidence = ev(listOf("Mês", "${year - 1}", "$year"), ms.map { listOf(months[it - 1], pct(value(s.id, f, it, year - 1)), pct(value(s.id, f, it))) })
                    if (delta <= -10) {
                        add("desempenho", "PIOR_QUE_ANO_ANTERIOR", "media", s.id, label, "$year", "ANO|${s.id}|$f|$year", "$label ${pts(delta)} abaixo de ${year - 1}", "Média de ${pct(avg)} no período, contra ${pct(avgPrev)} nos mesmos meses de ${year - 1}.", yearEvidence)
                        p.score += 8; p.reasons += "${pts(delta)} abaixo de ${year - 1}"
                    } else if (delta >= 15) add("desempenho", "MELHOR_QUE_ANO_ANTERIOR", "positivo", s.id, label, "$year", "ANO_MELHOR|${s.id}|$f|$year", "$label ${pts(delta)} acima de ${year - 1}", "Média de ${pct(avg)} no período, contra ${pct(avgPrev)} nos mesmos meses de ${year - 1}.", yearEvidence)
                }
                val hospital = hospMean[f]
                if (hospital != null && avg != null && avg <= hospital - 15) {
                    add("desempenho", "ABAIXO_DAS_UNIDADES", "media", s.id, label, "$year", "UNIDADES|${s.id}|$f|$year", "$label ${pts(avg - hospital)} abaixo da média das unidades", "Média de ${pct(avg)} na unidade, contra ${pct(hospital)} na média das unidades do hospital no mesmo período.", ev(listOf("", "Média no período"), listOf(listOf(s.name, pct(avg)), listOf("Média das unidades", pct(hospital)), listOf("Meta", "$target%")), listOf(true, false, false)))
                    p.score += 6; p.reasons += "${pts(avg - hospital)} abaixo das unidades"
                }
                if (status != "ok") { p.score += minOf(25.0, target - last.v); p.reasons.add(0, "${pct(last.v)} em ${mes(last.m, year)} (meta $target%)") }
                val reinc = last4.size >= 3 && last4.count { it.v < target } >= 3 && belowMonths.size >= 3
                if (reinc) {
                    val allBelow = belowMonths.size == points.size && points.size >= 4
                    persist += Persistent(label, target, belowMonths.size, points.size, avg, allBelow, last.v)
                    p.score += if (allBelow) 25 else 15; p.reasons += "fora da meta em ${belowMonths.size} de ${points.size} meses"
                } else if (status == "longe") add("desempenho", "FORA_DA_META", "media", s.id, label, mes(last.m, year), "FORA|${s.id}|$f|${ym(year, last.m)}", "$label em ${pct(last.v)}, meta $target%", "No último mês com dado (${mes(last.m, year)}) ficou ${pts(last.v - target)} abaixo da meta.", evidence)
                if (last4.size == 4 && last4.indices.all { it == 0 || last4[it].v < last4[it - 1].v } && last4[0].v - last4[3].v >= 5) {
                    add("problemas", "PIORA_RECORRENTE", "alta", s.id, label, "${mes(last4[0].m, year)} a ${mes(last4[3].m, year)}", "PIORA|${s.id}|$f|${ym(year, last4[3].m)}", "$label piora há 3 meses seguidos", "Caiu de ${pct(last4[0].v)} para ${pct(last4[3].v)} (${pts(last4[3].v - last4[0].v)}) em três quedas consecutivas.", ev(listOf("Mês", "Valor", "Variação"), last4.mapIndexed { i, x -> listOf(mes(x.m, year), pct(x.v), if (i > 0) "−" + pts(x.v - last4[i - 1].v) else "—") }, last4.indices.map { it > 0 }))
                    p.score += 12; p.reasons += "piora há 3 meses seguidos"
                }
            }
            panorama += XrayPanorama(s.id, s.name, rowCells, below, known, lastM)
            if (persist.isNotEmpty()) {
                val allBelow = persist.count { it.allBelow }; val single = persist.size == 1
                val severity = if (persist.size >= 5) "critica" else if (persist.size >= 2) "alta" else "media"
                val allDetail = if (allBelow == 0) "" else "; ${if (allBelow == persist.size) (if (single) "nenhum mês" else "em nenhum deles algum mês") else "$allBelow deles nunca"} atingiu a meta no período"
                add("problemas", "REINCIDENCIA", severity, s.id, if (single) persist[0].label else "${persist.size} indicadores", "$year", "REINCIDENCIA|${s.id}|$year",
                    if (single) "${persist[0].label} fora da meta em ${persist[0].below} de ${persist[0].of} meses" else "${persist.size} indicadores fora da meta de forma repetida",
                    "${if (single) "O indicador ficou" else "Os indicadores ficaram"} abaixo da meta em pelo menos 3 dos últimos 4 meses$allDetail. O resultado insatisfatório é persistente, não pontual: ${persist.joinToString("; ") { "${lc(it.label)} (média ${pct(it.avg)}, meta ${it.target}%)" }}.",
                    ev(listOf("Indicador", "Meses abaixo", "Média", "Último mês", "Meta"), persist.map { listOf(it.label, "${it.below} de ${it.of}", pct(it.avg), pct(it.last), "${it.target}%") }, persist.map { it.allBelow }))
            }
        }
        val consBy = findings.filter { it.dimension == "consistencia" && it.sectorId != null }.groupingBy { it.sectorId!! }.eachCount()
        val totalCons = consBy.values.sum(); val avgCons = if (consBy.isEmpty()) 0.0 else totalCons.toDouble() / consBy.size
        for ((sid, count) in consBy) if (count >= 3 && count >= avgCons * 2 && consBy.size >= 2) add("problemas", "INCONSISTENCIAS_CONCENTRADAS", "alta", sid, "Qualidade dos dados", "$year", "CONCENTRADAS|$sid|$year", "$count inconsistências na mesma unidade",
            "A unidade tem $count das $totalCons inconsistências do período (${floor(count * 100.0 / totalCons + 0.5).toInt()}%), bem acima da média de ${number(r1(avgCons))} por unidade. Vale rever com quem lança os dados.", ev(listOf("Inconsistência", "Período"), findings.filter { it.dimension == "consistencia" && it.sectorId == sid }.map { listOf(it.title, it.period ?: "") }))
        for (u in d.monitorSent) {
            val y = u.comp.substringBefore('-').toInt(); val m = u.comp.substringAfter('-').toInt()
            if (y != year || m !in from..to || (only != null && u.sectorId != only)) continue
            val row = tables.getValue("compliance")[key(u.sectorId, y, m)]?.values ?: continue
            val diffs = u.compliance.filter { (f, v) -> v != null && row[f] != null && abs(row.getValue(f)!! - v) > 0.5 }
            if (diffs.isNotEmpty()) add("problemas", "RELATORIOS_DIVERGENTES", "alta", u.sectorId, "Monitoramento x Dashboard", mes(m, y), "RELATORIOS|${u.sectorId}|${u.comp}", "Dashboard diferente do monitoramento enviado em ${diffs.size} ${if (diffs.size == 1) "indicador" else "indicadores"}", "O monitoramento enviado de ${mes(m, y)} calcula valores diferentes dos que estão no Dashboard. Uma planilha importada depois pode ter gravado por cima.", ev(listOf("Indicador", "Monitoramento", "Dashboard"), diffs.map { (f, v) -> listOf(indicators.find { it.first == f }?.second ?: f, pct(v), pct(row[f])) }, diffs.map { true }))
        }
        val priorities = perf.filter { it.score >= 15 && it.status != "ok" }.sortedByDescending { it.score }.take(10).map { XrayPriority(it.s.id, it.s.name, it.f, it.label, r1(it.last.v)!!, it.last.m, it.target, floor(it.score + 0.5).toInt(), it.reasons.toList()) }
        val notifMonths = active.flatMap { s -> ms.filter { key(s.id, year, it) in tables.getValue("notif_total") || key(s.id, year, it) in items }.map { s.id to it } }
        val notifOk = notifMonths.count { (s, m) -> findings.none { it.fp == "NOTIFICACOES|$s|${ym(year, m)}" || it.fp == "SEM_TOTAL|$s|${ym(year, m)}" } }
        findings.sortWith { a, b -> (severities.getValue(b.severity) - severities.getValue(a.severity)).takeIf { it != 0 } ?: compare(a.sector ?: "", b.sector ?: "").takeIf { it != 0 } ?: compare(a.title, b.title) }
        val byDim = dimensions.keys.associateWith { dim -> val fs = findings.filter { it.dimension == dim }; linkedMapOf("total" to fs.count { it.severity != "positivo" }, "positivo" to fs.count { it.severity == "positivo" }).apply { severities.keys.forEach { sev -> put(sev, fs.count { it.severity == sev }) } } }
        val metrics = XrayMetrics(if (expected > 0) r1(filled * 100.0 / expected) else null, if (notifMonths.isNotEmpty()) r1(notifOk * 100.0 / notifMonths.size) else null, if (cells > 0) r1(inTarget * 100.0 / cells) else null, cells, inTarget, findings.count { it.severity == "critica" }, hospMean.mapValues { r1(it.value) }, byDim)
        return out.copy(metrics = metrics, panorama = panorama, priorities = priorities, findings = findings)
    }
}
