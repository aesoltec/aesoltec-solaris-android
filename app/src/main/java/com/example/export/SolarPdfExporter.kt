package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.local.AppSettings
import com.example.data.local.SolarProjectMapper
import com.example.data.local.SolarProjectWithDetails
import com.example.domain.engine.AdviceSeverity
import com.example.domain.engine.SolarAdvisorEngine
import com.example.domain.engine.SolarSizingCalculator
import com.example.domain.model.InstallationMode
import com.example.domain.model.MeasurementUnitSystem
import com.example.domain.model.ProjectStatus
import com.example.domain.model.SolarProjectInput
import com.example.domain.model.SolarSizingResult
import com.example.domain.model.UnitConverter
import com.itextpdf.io.font.constants.StandardFonts
import com.itextpdf.io.image.ImageDataFactory
import com.itextpdf.kernel.colors.ColorConstants
import com.itextpdf.kernel.colors.DeviceRgb
import com.itextpdf.kernel.font.PdfFont
import com.itextpdf.kernel.font.PdfFontFactory
import com.itextpdf.kernel.geom.PageSize
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfWriter
import com.itextpdf.layout.Document
import com.itextpdf.layout.borders.Border
import com.itextpdf.layout.borders.SolidBorder
import com.itextpdf.layout.element.AreaBreak
import com.itextpdf.layout.element.Cell
import com.itextpdf.layout.element.Image
import com.itextpdf.layout.element.Paragraph
import com.itextpdf.layout.element.Table
import com.itextpdf.layout.element.Text
import com.itextpdf.layout.properties.AreaBreakType
import com.itextpdf.layout.properties.TextAlignment
import com.itextpdf.layout.properties.UnitValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Générateur PDF professionnel basé sur iText 8 Android à partir des entités Room
 * (SolarProjectEntity, ApplianceEntity, SystemConfigurationEntity).
 */
object SolarPdfExporter {

    private val monthLabels = listOf("Jan", "Fév", "Mar", "Avr", "Mai", "Jun", "Jul", "Aoû", "Sep", "Oct", "Nov", "Déc")

    private val rgbNavy = DeviceRgb(15, 41, 66)
    private val rgbAmber = DeviceRgb(217, 119, 6)
    private val rgbEmerald = DeviceRgb(5, 150, 105)
    private val rgbTerracotta = DeviceRgb(194, 65, 12)
    private val rgbSlate = DeviceRgb(30, 41, 59)
    private val rgbMuted = DeviceRgb(100, 116, 139)
    private val rgbCardBg = DeviceRgb(248, 250, 252)
    private val rgbBorder = DeviceRgb(203, 213, 225)

    suspend fun exportFromRoomDetails(
        context: Context,
        details: SolarProjectWithDetails,
        result: SolarSizingResult? = null,
        appSettings: AppSettings = AppSettings()
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val input = SolarProjectMapper.toInput(details)
            val sizing = result ?: SolarSizingCalculator.calculate(input, appSettings.defaultGridSubscriptionAnnual)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = details.project.name
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .ifBlank { "projet_solaire" }
                .take(32)
            val suffix = if (input.status == ProjectStatus.COMPLETED) "_FINALISE" else ""
            val file = File(exportDir, "AESOLTEC_Solaris_${safeName}${suffix}.pdf")
            FileOutputStream(file).use { out ->
                buildItextPdf(details, input, sizing, out, appSettings)
            }
            file
        }
    }

    suspend fun exportToCacheFile(
        context: Context,
        input: SolarProjectInput,
        result: SolarSizingResult,
        appSettings: AppSettings = AppSettings()
    ): Result<File> {
        val mapped = SolarProjectMapper.toEntities(input, result)
        val details = SolarProjectWithDetails(
            project = mapped.project,
            appliances = mapped.appliances,
            systemConfig = mapped.systemConfig
        )
        return exportFromRoomDetails(context, details, result, appSettings)
    }

    suspend fun writePdfToStream(
        input: SolarProjectInput,
        result: SolarSizingResult,
        outputStream: OutputStream,
        appSettings: AppSettings = AppSettings()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val mapped = SolarProjectMapper.toEntities(input, result)
            val details = SolarProjectWithDetails(
                project = mapped.project,
                appliances = mapped.appliances,
                systemConfig = mapped.systemConfig
            )
            buildItextPdf(details, input, result, outputStream, appSettings)
        }
    }

    suspend fun writeRoomDetailsToStream(
        details: SolarProjectWithDetails,
        result: SolarSizingResult,
        outputStream: OutputStream,
        appSettings: AppSettings = AppSettings()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val input = SolarProjectMapper.toInput(details)
            buildItextPdf(details, input, result, outputStream, appSettings)
        }
    }

    private fun buildItextPdf(
        details: SolarProjectWithDetails,
        input: SolarProjectInput,
        result: SolarSizingResult,
        outputStream: OutputStream,
        appSettings: AppSettings = AppSettings()
    ) {
        val writer = PdfWriter(outputStream)
        val pdfDoc = PdfDocument(writer)
        val doc = Document(pdfDoc, PageSize.A4)
        doc.setMargins(28f, 28f, 28f, 28f)

        val boldFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD)
        val regularFont = PdfFontFactory.createFont(StandardFonts.HELVETICA)
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date(details.project.updatedAt))

        try {
            // ===== PAGE 1: EN-TÊTE ROOM, SYNTHÈSE TECHNIQUE & ÉQUIPEMENTS =====
            addBanner(
                doc = doc,
                boldFont = boldFont,
                regularFont = regularFont,
                details = details,
                input = input,
                dateStr = dateStr
            )

            // 3 Hero KPI cells
            val kpiTable = Table(UnitValue.createPercentArray(floatArrayOf(1f, 1f, 1f)))
                .useAllAvailableWidth()
                .setMarginBottom(12f)
            kpiTable.addCell(
                kpiCell(
                    label = "SURFACE NÉCESSAIRE",
                    value = "${fmt(result.netPanelSurfaceM2, 1)} m²",
                    sub = "${fmt(result.totalSurfaceWithMarginM2, 1)} m² avec marge (+${input.spacingMarginPercent.roundToInt()}%)",
                    accent = rgbAmber,
                    boldFont = boldFont,
                    regularFont = regularFont
                )
            )
            kpiTable.addCell(
                kpiCell(
                    label = "CHAMP PHOTOVOLTAÏQUE",
                    value = "${result.panelCount} panneaux",
                    sub = "${fmt(result.installedPeakPowerKwc, 2)} kWc (${input.panelPowerWp} Wc/u)",
                    accent = rgbNavy,
                    boldFont = boldFont,
                    regularFont = regularFont
                )
            )
            kpiTable.addCell(
                kpiCell(
                    label = "PRODUCTION ESTIMÉE",
                    value = "${result.estimatedAnnualProductionKwh.roundToInt()} kWh/an",
                    sub = "Couverture ${result.coverageRatioPercent.roundToInt()}% • ${result.co2AvoidedKgPerYear.roundToInt()} kg CO2/an",
                    accent = rgbEmerald,
                    boldFont = boldFont,
                    regularFont = regularFont
                )
            )
            doc.add(kpiTable)

            // Section 1: Configuration Système (Room system_configurations)
            doc.add(sectionTitle("1. Configuration système & Dimensionnement (Base Room)", boldFont))
            val sysRows = mutableListOf(
                "Statut de la fiche" to if (input.status == ProjectStatus.COMPLETED) "FICHE FINALISÉE (Room #${details.project.id})" else "EN COURS (Room #${details.project.id})",
                "Régime & Tension bus" to "${input.loadRegime.label} • Bus ${result.resolvedSystemVoltageV} V (pointe ~${fmt(result.estimatedLoadCurrentA, 1)} A)",
                "Consommation journalière / annuelle" to "${fmt(result.dailyEnergyKwh, 2)} kWh/j (${result.effectiveAnnualConsumptionKwh.roundToInt()} kWh/an)",
                "Irradiation (GHI / HSP)" to "GHI ${fmt(input.dailyGhiKwhM2 ?: (input.dailyHsp * 0.91), 2)} | HSP eff. ${fmt(result.effectiveDailyHsp, 2)} kWh/m²/j (${input.irradiationSource.label}) • ${input.orientation.label}",
                "Modules PV & Ratio PR" to "${result.panelCount} × ${input.panelPowerWp} Wc (${fmt(input.panelAreaM2, 2)} m²/u) • PR ${(result.performanceRatio * 100).roundToInt()}%"
            )
            if (input.mode != InstallationMode.OFF_GRID) {
                sysRows.add("Compteur réseau" to "${input.meterPhase.shortLabel} • ${input.meterAmperageA} A (${fmt(result.meterSubscribedKva, 1)} kVA)")
            }
            if (input.mode != InstallationMode.GRID_TIED) {
                sysRows.add("Autonomie & Parc batteries" to "${input.autonomyDays} j • ${input.batteryType.shortLabel} : ${result.totalBatteryCount}× ${result.batteryUnitVoltageV}V ${result.batteryUnitCapacityAh}Ah (${result.batterySeriesCount}S×${result.batteryParallelCount}P)")
                sysRows.add("Régulateur MPPT idéal" to result.idealRegulatorLabel)
            }
            sysRows.add("Onduleur / Convertisseur" to result.recommendedInverterLabel)
            val pvLenFormatted = UnitConverter.formatLength(input.pvToRegulatorDistanceM, appSettings.unitSystem, 1)
            sysRows.add("Liaison PV saisie (Room)" to "$pvLenFormatted • ${fmt(input.pvToRegulatorCableMm2, 1)} mm² (${input.pvCableKind.shortLabel})")
            if (input.mode != InstallationMode.GRID_TIED) {
                val batLenFormatted = UnitConverter.formatLength(input.regToBatteryDistanceM, appSettings.unitSystem, 1)
                sysRows.add("Liaison Régulateur <-> Bat." to "$batLenFormatted • ${fmt(input.regToBatteryCableMm2, 1)} mm² (${input.regToBatteryCableKind.shortLabel})")
            }
            doc.add(buildKeyValueTable(sysRows, boldFont, regularFont))

            // Section 2: Équipements saisis (Room project_appliances)
            if (details.appliances.isNotEmpty()) {
                doc.add(sectionTitle("2. Inventaire des équipements saisis (${details.appliances.size} postes Room)", boldFont))
                val appTable = Table(UnitValue.createPercentArray(floatArrayOf(2.6f, 0.9f, 1.0f, 0.8f, 1.0f, 1.2f)))
                    .useAllAvailableWidth()
                    .setMarginBottom(10f)
                listOf("Équipement", "Tension", "Puiss.", "Qté", "Durée/j", "Énergie/j").forEach { col ->
                    appTable.addHeaderCell(
                        Cell().add(Paragraph(pdfSafe(col)).setFont(boldFont).setFontSize(8.5f).setFontColor(ColorConstants.WHITE))
                            .setBackgroundColor(rgbNavy)
                            .setPadding(5f)
                    )
                }
                details.appliances.take(14).forEachIndexed { idx, app ->
                    val bg = if (idx % 2 == 0) rgbCardBg else ColorConstants.WHITE
                    val dailyKwh = (app.powerWatts * app.quantity * app.hoursPerDay) / 1000.0
                    listOf(
                        app.name,
                        "${app.voltageV} V",
                        "${app.powerWatts} W",
                        "${app.quantity}",
                        "${fmt(app.hoursPerDay, 1)} h",
                        "${fmt(dailyKwh, 2)} kWh"
                    ).forEachIndexed { colIdx, text ->
                        appTable.addCell(
                            Cell().add(Paragraph(pdfSafe(text)).setFont(regularFont).setFontSize(8.5f).setFontColor(rgbSlate))
                                .setBackgroundColor(bg)
                                .setBorder(SolidBorder(rgbBorder, 0.5f))
                                .setTextAlignment(if (colIdx == 0) TextAlignment.LEFT else TextAlignment.RIGHT)
                                .setPadding(4f)
                        )
                    }
                }
                doc.add(appTable)
            }

            // ===== PAGE 2: COURBE ANNUELLE PRODUCTION/CONSO & RENTABILITÉ =====
            doc.add(AreaBreak(AreaBreakType.NEXT_PAGE))
            doc.add(sectionTitle("3. Courbe annuelle : Production solaire estimée vs Consommation (kWh)", boldFont))

            val annualCurveBytes = renderAnnualCurvePng(
                production = result.monthlyProductionKwh,
                consumption = result.monthlyConsumptionKwh
            )
            if (annualCurveBytes != null && annualCurveBytes.isNotEmpty()) {
                val curveImg = Image(ImageDataFactory.create(annualCurveBytes))
                    .setWidth(UnitValue.createPercentValue(100f))
                    .setMarginBottom(10f)
                doc.add(curveImg)
            }

            // Monthly breakdown summary table
            val monthTable = Table(UnitValue.createPercentArray(floatArrayOf(1.1f, 1.3f, 1.3f, 1.3f)))
                .useAllAvailableWidth()
                .setMarginBottom(12f)
            listOf("Mois", "Production PV (kWh)", "Consommation (kWh)", "Solde mensuel (kWh)").forEach { col ->
                monthTable.addHeaderCell(
                    Cell().add(Paragraph(pdfSafe(col)).setFont(boldFont).setFontSize(8.5f).setFontColor(ColorConstants.WHITE))
                        .setBackgroundColor(rgbNavy)
                        .setPadding(4.5f)
                )
            }
            for (i in 0 until 12) {
                val prod = result.monthlyProductionKwh.getOrElse(i) { 0.0 }
                val cons = result.monthlyConsumptionKwh.getOrElse(i) { 0.0 }
                val diff = prod - cons
                val bg = if (i % 2 == 0) rgbCardBg else ColorConstants.WHITE
                listOf(
                    monthLabels[i],
                    "${prod.roundToInt()} kWh",
                    "${cons.roundToInt()} kWh",
                    "${if (diff >= 0) "+" else ""}${diff.roundToInt()} kWh"
                ).forEachIndexed { colIdx, text ->
                    monthTable.addCell(
                        Cell().add(Paragraph(pdfSafe(text)).setFont(regularFont).setFontSize(8.3f).setFontColor(rgbSlate))
                            .setBackgroundColor(bg)
                            .setBorder(SolidBorder(rgbBorder, 0.5f))
                            .setTextAlignment(if (colIdx == 0) TextAlignment.LEFT else TextAlignment.RIGHT)
                            .setPadding(3.5f)
                    )
                }
            }
            doc.add(monthTable)

            // Section 4: Rentabilité 25 ans & Économies vs Réseau Classique
            val roi = result.profitability
            val curr = appSettings.currencySymbol
            doc.add(sectionTitle("4. Économies annuelles vs Réseau classique & Rentabilité (25 ans)", boldFont))
            val roiRows = listOf(
                "Coût brut / Aides / Investissement net" to "${roi.estimatedGrossCost.roundToInt()} $curr  |  Aides -${input.subsidyAmount.roundToInt()} $curr  |  Net ${roi.netInvestment.roundToInt()} $curr",
                "Facture annuelle Réseau classique -> Avec solaire" to "${roi.annualBillBeforeSolar.roundToInt()} $curr/an -> ${roi.annualBillAfterSolar.roundToInt()} $curr/an (-${roi.billReductionPercent.roundToInt()}%)",
                "Économies financières annuelles & mensuelles" to "+${roi.annualNetSavings.roundToInt()} $curr/an (+${roi.monthlyNetSavings.roundToInt()} $curr/mois) • Autoconso ${roi.selfConsumedKwhYear1.roundToInt()} kWh (${roi.annualSelfConsumptionSavings.roundToInt()} $curr) + Surplus ${roi.annualSurplusRevenue.roundToInt()} $curr",
                "Temps de retour (ROI) & Gains cumulés" to "${roi.paybackFormatted} • Éco. 10 ans : +${roi.savings10Years.roundToInt()} $curr • Gain net 25 ans : ${roi.netGain25Years.roundToInt()} $curr (${roi.roi25YearsPercent.roundToInt()}%)"
            )
            doc.add(buildKeyValueTable(roiRows, boldFont, regularFont))

            // ===== PAGE 3: SCHÉMAS DE CÂBLAGE, PROTECTIONS & CONSEILS TECHNIQUES =====
            doc.add(AreaBreak(AreaBreakType.NEXT_PAGE))
            doc.add(sectionTitle("5. Schémas de câblage complet & Combinaisons PV / Batteries", boldFont))

            val schematicBytes = renderWiringSchematicPagePng(input, result)
            if (schematicBytes != null && schematicBytes.isNotEmpty()) {
                val schematicImg = Image(ImageDataFactory.create(schematicBytes))
                    .setWidth(UnitValue.createPercentValue(100f))
                    .setMarginBottom(10f)
                doc.add(schematicImg)
            }

            val wiring = result.wiringSpec
            val protRows = mutableListOf(
                "Câble solaire PV & Fusibles gPV" to "${wiring.pvCableSectionMm2} mm² H1Z2Z2-K • Fusible gPV ${wiring.pvFuseOrBreakerAmps} A (${wiring.pvStringVmpV.roundToInt()} Vmp / ${wiring.pvStringVocColdV.roundToInt()} Voc froid)",
                "Départ charges (${input.loadRegime.shortLabel}) & Terre PE" to "${wiring.acCableSectionMm2} mm² • Disj. ${wiring.acBreakerAmps} A • Terre PE ${wiring.earthCableSectionMm2} mm²"
            )
            if (input.mode != InstallationMode.GRID_TIED) {
                protRows.add(
                    1,
                    "Liaison batteries & Protection DC" to "${wiring.batteryCableSectionMm2} mm² Souple Cl.5 • Fusible Mega ${wiring.batteryFuseAmps} A"
                )
            }
            doc.add(buildKeyValueTable(protRows, boldFont, regularFont))

            doc.add(sectionTitle("6. Conseils Techniques & Conformité normative (UTE C 15-712 / EN 50618)", boldFont))
            val adviceItems = SolarAdvisorEngine.analyzeProject(
                input = input,
                result = result,
                unitSystem = appSettings.unitSystem,
                rooftopAmbientTempC = appSettings.rooftopAmbientTempC,
                maxPvDropPct = appSettings.maxPvVoltageDropPercent,
                maxBatDropPct = appSettings.maxBatteryVoltageDropPercent,
                safetyCurrentFactor = appSettings.safetyCurrentFactor
            ).take(6)
            adviceItems.forEach { tip ->
                val accent = when (tip.severity) {
                    AdviceSeverity.WARNING -> rgbTerracotta
                    AdviceSeverity.SUCCESS -> rgbEmerald
                    AdviceSeverity.INFO -> rgbAmber
                }
                val box = Paragraph()
                    .add(Text(pdfSafe("[${tip.category}] ${tip.title}")).setFont(boldFont).setFontSize(8.8f).setFontColor(accent))
                    .add("\n")
                    .add(Text(pdfSafe(tip.body)).setFont(regularFont).setFontSize(8.2f).setFontColor(rgbSlate))
                    .setBackgroundColor(rgbCardBg)
                    .setBorder(SolidBorder(rgbBorder, 0.5f))
                    .setBorderLeft(SolidBorder(accent, 3f))
                    .setPadding(6f)
                    .setMarginBottom(5f)
                doc.add(box)
            }

            if (input.notes.isNotBlank()) {
                doc.add(
                    Paragraph(pdfSafe("Notes projet : ${input.notes}"))
                        .setFont(regularFont)
                        .setFontSize(8.5f)
                        .setFontColor(rgbMuted)
                        .setMarginTop(6f)
                )
            }

            doc.add(
                Paragraph(pdfSafe("Document généré hors-ligne par AESOLTEC Solaris (iText PDF • Données Room #${details.project.id})"))
                    .setFont(regularFont)
                    .setFontSize(8f)
                    .setFontColor(rgbMuted)
                    .setTextAlignment(TextAlignment.CENTER)
                    .setMarginTop(8f)
            )
        } finally {
            doc.close()
        }
    }

    private fun addBanner(
        doc: Document,
        boldFont: PdfFont,
        regularFont: PdfFont,
        details: SolarProjectWithDetails,
        input: SolarProjectInput,
        dateStr: String
    ) {
        val statusText = if (input.status == ProjectStatus.COMPLETED) {
            "FICHE FINALISÉE"
        } else {
            "DIMENSIONNEMENT EN COURS"
        }
        val statusBg = if (input.status == ProjectStatus.COMPLETED) rgbEmerald else rgbAmber
        val coordsText = if (input.latitude != null && input.longitude != null) {
            String.format(Locale.US, " (GPS %.3f°, %.3f°)", input.latitude, input.longitude)
        } else ""

        val headerTable = Table(UnitValue.createPercentArray(floatArrayOf(3.5f, 1.3f)))
            .useAllAvailableWidth()
            .setMarginBottom(12f)

        val leftCell = Cell()
            .setBackgroundColor(rgbNavy)
            .setBorder(Border.NO_BORDER)
            .setBorderBottom(SolidBorder(rgbAmber, 3f))
            .setPadding(12f)
            .add(
                Paragraph(pdfSafe("AESOLTEC Solaris • Fiche de Dimensionnement Solaire"))
                    .setFont(boldFont)
                    .setFontSize(14f)
                    .setFontColor(ColorConstants.WHITE)
            )
            .add(
                Paragraph(pdfSafe("Projet : ${details.project.name}  |  Mode : ${input.mode.label}"))
                    .setFont(regularFont)
                    .setFontSize(9.5f)
                    .setFontColor(ColorConstants.LIGHT_GRAY)
            )
            .add(
                Paragraph(pdfSafe("Site : ${details.project.clientLocationName}$coordsText  •  Maj le $dateStr"))
                    .setFont(regularFont)
                    .setFontSize(9f)
                    .setFontColor(ColorConstants.LIGHT_GRAY)
            )

        val rightCell = Cell()
            .setBackgroundColor(rgbNavy)
            .setBorder(Border.NO_BORDER)
            .setBorderBottom(SolidBorder(rgbAmber, 3f))
            .setPadding(12f)
            .setTextAlignment(TextAlignment.RIGHT)
            .add(
                Paragraph(pdfSafe(statusText))
                    .setFont(boldFont)
                    .setFontSize(9f)
                    .setFontColor(ColorConstants.WHITE)
                    .setBackgroundColor(statusBg)
                    .setPadding(5f)
                    .setTextAlignment(TextAlignment.CENTER)
            )

        headerTable.addCell(leftCell)
        headerTable.addCell(rightCell)
        doc.add(headerTable)
    }

    private fun kpiCell(
        label: String,
        value: String,
        sub: String,
        accent: DeviceRgb,
        boldFont: PdfFont,
        regularFont: PdfFont
    ): Cell {
        return Cell()
            .setBackgroundColor(rgbCardBg)
            .setBorder(SolidBorder(rgbBorder, 0.7f))
            .setBorderLeft(SolidBorder(accent, 3.5f))
            .setPadding(8f)
            .add(Paragraph(pdfSafe(label)).setFont(boldFont).setFontSize(7.5f).setFontColor(rgbMuted))
            .add(Paragraph(pdfSafe(value)).setFont(boldFont).setFontSize(13f).setFontColor(rgbSlate))
            .add(Paragraph(pdfSafe(sub)).setFont(regularFont).setFontSize(7.8f).setFontColor(rgbMuted))
    }

    private fun sectionTitle(title: String, boldFont: PdfFont): Paragraph {
        return Paragraph(pdfSafe(title))
            .setFont(boldFont)
            .setFontSize(11f)
            .setFontColor(rgbNavy)
            .setMarginTop(8f)
            .setMarginBottom(5f)
    }

    private fun buildKeyValueTable(
        rows: List<Pair<String, String>>,
        boldFont: PdfFont,
        regularFont: PdfFont
    ): Table {
        val table = Table(UnitValue.createPercentArray(floatArrayOf(1.7f, 2.5f)))
            .useAllAvailableWidth()
            .setMarginBottom(8f)
        rows.forEachIndexed { idx, (k, v) ->
            val bg = if (idx % 2 == 0) rgbCardBg else ColorConstants.WHITE
            table.addCell(
                Cell().add(Paragraph(pdfSafe(k)).setFont(regularFont).setFontSize(8.5f).setFontColor(rgbMuted))
                    .setBackgroundColor(bg)
                    .setBorder(SolidBorder(rgbBorder, 0.5f))
                    .setPadding(4.5f)
            )
            table.addCell(
                Cell().add(Paragraph(pdfSafe(v)).setFont(boldFont).setFontSize(8.5f).setFontColor(rgbSlate))
                    .setBackgroundColor(bg)
                    .setBorder(SolidBorder(rgbBorder, 0.5f))
                    .setTextAlignment(TextAlignment.RIGHT)
                    .setPadding(4.5f)
            )
        }
        return table
    }

    private fun renderAnnualCurvePng(
        production: List<Double>,
        consumption: List<Double>
    ): ByteArray? = runCatching {
        val w = 1000
        val h = 380
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) ?: return@runCatching null
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val amber = Color.parseColor("#D97706")
        val navy = Color.parseColor("#0F2942")
        val gridCol = Color.parseColor("#E2E8F0")
        val muted = Color.parseColor("#64748B")

        val left = 84f
        val right = w - 28f
        val top = 46f
        val bottom = h - 46f
        val cw = right - left
        val ch = bottom - top

        val maxVal = max(production.maxOrNull() ?: 100.0, consumption.maxOrNull() ?: 100.0).coerceAtLeast(10.0)
        val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gridCol; strokeWidth = 1.5f }
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 19f }

        // Legend
        val prodLineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = amber; strokeWidth = 5f; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        }
        val consLineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; strokeWidth = 5f; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(left, 20f, left + 36f, 20f, prodLineP)
        canvas.drawText("Production solaire estimée (kWh)", left + 44f, 26f, lblP)
        canvas.drawLine(left + 390f, 20f, left + 426f, 20f, consLineP)
        canvas.drawText("Consommation estimée (kWh)", left + 434f, 26f, lblP)

        for (step in 0..4) {
            val frac = step / 4f
            val ly = bottom - frac * ch
            canvas.drawLine(left, ly, right, ly, gridP)
            val tick = (maxVal * frac).roundToInt()
            canvas.drawText("$tick", 10f, ly + 6f, lblP)
        }

        val prodPath = Path()
        val prodArea = Path()
        val consPath = Path()
        for (i in 0 until 12) {
            val px = left + (i / 11f) * cw
            val pyP = bottom - ((production.getOrElse(i) { 0.0 } / maxVal) * ch).toFloat()
            val pyC = bottom - ((consumption.getOrElse(i) { 0.0 } / maxVal) * ch).toFloat()
            if (i == 0) {
                prodPath.moveTo(px, pyP)
                prodArea.moveTo(px, bottom)
                prodArea.lineTo(px, pyP)
                consPath.moveTo(px, pyC)
            } else {
                prodPath.lineTo(px, pyP)
                prodArea.lineTo(px, pyP)
                consPath.lineTo(px, pyC)
            }
            if (i == 11) {
                prodArea.lineTo(px, bottom)
                prodArea.close()
            }
            canvas.drawText(monthLabels[i], px - 16f, bottom + 28f, lblP)
        }

        val areaP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 217, 119, 6)
            style = Paint.Style.FILL
        }
        canvas.drawPath(prodArea, areaP)
        canvas.drawPath(prodPath, prodLineP)
        canvas.drawPath(consPath, consLineP)

        val dotProd = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amber }
        val dotCons = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy }
        for (i in 0 until 12) {
            val px = left + (i / 11f) * cw
            val pyP = bottom - ((production.getOrElse(i) { 0.0 } / maxVal) * ch).toFloat()
            val pyC = bottom - ((consumption.getOrElse(i) { 0.0 } / maxVal) * ch).toFloat()
            canvas.drawCircle(px, pyP, 6.5f, dotProd)
            canvas.drawCircle(px, pyC, 5.5f, dotCons)
        }

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        out.toByteArray()
    }.getOrNull()

    private fun renderWiringSchematicPagePng(
        input: SolarProjectInput,
        result: SolarSizingResult
    ): ByteArray? = runCatching {
        val w = 1000
        val h = 580
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) ?: return@runCatching null
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val navy = Color.parseColor("#0F2942")
        val amber = Color.parseColor("#D97706")
        val emerald = Color.parseColor("#059669")
        val terracotta = Color.parseColor("#C2410C")
        val slateText = Color.parseColor("#1E293B")
        val mutedText = Color.parseColor("#64748B")
        val border = Color.parseColor("#CBD5E1")
        val posRed = Color.parseColor("#DC2626")
        val negBlue = Color.parseColor("#1D4ED8")

        drawPdfFullWiring(canvas, 10f, 10f, w - 20f, 320f, input, result, navy, amber, emerald, terracotta, posRed, negBlue, slateText, mutedText)
        val halfW = (w - 36f) / 2f
        if (input.mode != InstallationMode.GRID_TIED) {
            drawPdfPvCombination(canvas, 10f, 344f, halfW, 224f, input, result, navy, amber, posRed, negBlue, slateText, mutedText, border)
            drawPdfBatteryCombination(canvas, 26f + halfW, 344f, halfW, 224f, result, emerald, amber, posRed, negBlue, slateText, mutedText, border)
        } else {
            drawPdfPvCombination(canvas, 10f, 344f, w - 20f, 224f, input, result, navy, amber, posRed, negBlue, slateText, mutedText, border)
        }

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        out.toByteArray()
    }.getOrNull()

    private fun drawPdfFullWiring(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        input: SolarProjectInput,
        result: SolarSizingResult,
        navy: Int,
        amber: Int,
        emerald: Int,
        terracotta: Int,
        posRed: Int,
        negBlue: Int,
        textColor: Int,
        mutedColor: Int
    ) {
        val wiring = result.wiringSpec
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 1.6f
        }
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), 14f, 14f, bg)
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), 14f, 14f, borderP)

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor; textSize = 15f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textAlign = Paint.Align.CENTER
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor; textSize = 13f; textAlign = Paint.Align.CENTER
        }
        val wireP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor; textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textAlign = Paint.Align.CENTER
        }
        val posP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = posRed; strokeWidth = 3f }
        val negP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = negBlue; strokeWidth = 3f }
        val acP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amber; strokeWidth = 3.5f }

        fun box(cx: Float, cy: Float, bw: Float, bh: Float, strokeCol: Int, t: String, l1: String, l2: String) {
            val rect = RectF(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f)
            val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val stP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = strokeCol; style = Paint.Style.STROKE; strokeWidth = 2.4f }
            canvas.drawRoundRect(rect, 10f, 10f, fillP)
            canvas.drawRoundRect(rect, 10f, 10f, stP)
            canvas.drawText(t, cx, rect.top + bh * 0.34f, titleP)
            canvas.drawText(l1, cx, rect.top + bh * 0.62f, subP)
            if (l2.isNotEmpty()) canvas.drawText(l2, cx, rect.top + bh * 0.86f, subP)
        }

        fun dcLine(x1: Float, y1: Float, x2: Float, y2: Float, lbl: String) {
            canvas.drawLine(x1, y1 - 4f, x2, y2 - 4f, posP)
            canvas.drawLine(x1, y1 + 4f, x2, y2 + 4f, negP)
            canvas.drawText(lbl, (x1 + x2) / 2f, (y1 + y2) / 2f - 10f, wireP)
        }

        val bw = w * 0.26f
        val bh = 70f
        val c1 = x + w * 0.17f
        val c2 = x + w * 0.50f
        val c3 = x + w * 0.83f
        val r1 = y + 54f
        val r2 = y + 168f
        val r3 = y + 258f

        val pvTopo = if (wiring.pvParallelCount > 1) "${wiring.pvSeriesCount}S×${wiring.pvParallelCount}P" else "${result.panelCount} en série"
        box(c1, r1, bw, bh, amber, "CHAMP PV", "${result.panelCount} pan. (${fmt(result.installedPeakPowerKwc, 1)} kWc)", pvTopo)
        box(c2, r1, bw, bh, terracotta, "COFFRET DC PV", "Parafoudre + Sect.", "Fus. gPV ${wiring.pvFuseOrBreakerAmps} A")
        dcLine(c1 + bw / 2f, r1, c2 - bw / 2f, r1, "${wiring.pvCableSectionMm2} mm²")

        if (input.mode == InstallationMode.GRID_TIED) {
            box(c3, r1, bw, bh, navy, "ONDULEUR RÉSEAU", "${result.recommendedInverterVa} VA", input.meterPhase.shortLabel)
            dcLine(c2 + bw / 2f, r1, c3 - bw / 2f, r1, "${wiring.pvCableSectionMm2} mm²")
            canvas.drawLine(c3, r1 + bh / 2f, c3, r2 - bh / 2f, acP)
            box(c3, r2, bw, bh, terracotta, "COFFRET AC", "Diff 30mA + ${wiring.acBreakerAmps}A", "${wiring.acCableSectionMm2} mm² AC")
            box(c2, r2, bw, bh, emerald, "CHARGES", input.loadRegime.shortLabel, "~${fmt(result.estimatedLoadCurrentA, 1)} A")
            box(c1, r2, bw, bh, navy, "COMPTEUR RÉSEAU", "${input.meterAmperageA} A (${fmt(result.meterSubscribedKva, 1)} kVA)", "Injection / Conso")
            canvas.drawLine(c3 - bw / 2f, r2, c2 + bw / 2f, r2, acP)
            canvas.drawLine(c2 - bw / 2f, r2, c1 + bw / 2f, r2, acP)
        } else {
            box(c3, r1, bw, bh, navy, "RÉGULATEUR MPPT", "${result.idealRegulatorAmps} A • ${result.idealRegulatorMaxPvV}V", "Bus ${result.resolvedSystemVoltageV}V DC")
            dcLine(c2 + bw / 2f, r1, c3 - bw / 2f, r1, "${wiring.pvCableSectionMm2} mm²")
            dcLine(c3, r1 + bh / 2f, c3, r2 - bh / 2f, "${wiring.batteryCableSectionMm2} mm²")
            box(c3, r2, bw, bh, emerald, "PARC BATTERIES", "${result.totalBatteryCount} bat (${result.batterySeriesCount}S×${result.batteryParallelCount}P)", "Fusible ${wiring.batteryFuseAmps} A")

            if (input.loadRegime.isDc && input.mode == InstallationMode.OFF_GRID) {
                box(c2, r2, bw, bh, amber, "TABLEAU DC ${result.resolvedSystemVoltageV}V", "Disj. DC ${wiring.acBreakerAmps} A", "Sans onduleur")
                box(c1, r2, bw, bh, navy, "ÉQUIPEMENTS DC", input.loadRegime.shortLabel, "~${fmt(result.estimatedLoadCurrentA, 1)} A")
                dcLine(c3 - bw / 2f, r2, c2 + bw / 2f, r2, "${wiring.batteryCableSectionMm2} mm²")
                dcLine(c2 - bw / 2f, r2, c1 + bw / 2f, r2, "${wiring.acCableSectionMm2} mm²")
            } else {
                val invName = if (input.mode == InstallationMode.HYBRID) "ONDULEUR HYBRIDE" else "CONVERTISSEUR"
                box(c2, r2, bw, bh, navy, invName, "${result.recommendedInverterVa} VA", "${result.resolvedSystemVoltageV}V -> AC")
                dcLine(c3 - bw / 2f, r2, c2 + bw / 2f, r2, "${wiring.batteryCableSectionMm2} mm²")
                box(c1, r2, bw, bh, terracotta, "COFFRET AC", "Diff 30mA • ${wiring.acBreakerAmps} A", "${wiring.acCableSectionMm2} mm² AC")
                canvas.drawLine(c2 - bw / 2f, r2, c1 + bw / 2f, r2, acP)
                box(c1, r3, bw, 50f, emerald, "CHARGES ${input.loadRegime.shortLabel}", "~${fmt(result.estimatedLoadCurrentA, 1)} A max", "")
                canvas.drawLine(c1, r2 + bh / 2f, c1, r3 - 25f, acP)
                if (input.mode == InstallationMode.HYBRID) {
                    box(c2, r3, bw, 50f, navy, "RÉSEAU / COMPTEUR", "${input.meterPhase.shortLabel} ${input.meterAmperageA}A", "")
                    canvas.drawLine(c2, r2 + bh / 2f, c2, r3 - 25f, acP)
                }
            }
        }

        val earthP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emerald; strokeWidth = 2.4f }
        canvas.drawLine(x + 36f, y + h - 18f, x + w - 36f, y + h - 18f, earthP)
        canvas.drawText("Terre PE (Cuivre ${wiring.earthCableSectionMm2} mm²)", c2, y + h - 26f, wireP)
    }

    private fun drawPdfPvCombination(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        input: SolarProjectInput,
        result: SolarSizingResult,
        navy: Int,
        amber: Int,
        posRed: Int,
        negBlue: Int,
        textColor: Int,
        mutedColor: Int,
        borderColor: Int
    ) {
        val wiring = result.wiringSpec
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderColor; style = Paint.Style.STROKE; strokeWidth = 1.6f }
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), 10f, 10f, bg)
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), 10f, 10f, borderP)

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor; textSize = 15f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedColor; textSize = 13f }
        val desc = if (wiring.pvParallelCount > 1) {
            "${wiring.pvParallelCount} chaînes (${wiring.pvStrings.joinToString("+")} pan.)"
        } else {
            "1 chaîne de ${result.panelCount} pan. en série"
        }
        canvas.drawText("Combinaison Panneaux PV", x + 14f, y + 24f, titleP)
        canvas.drawText("$desc • ${wiring.pvStringVmpV.roundToInt()}Vmp", x + 14f, y + 43f, subP)

        val pvFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy }
        val pvStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amber; style = Paint.Style.STROKE; strokeWidth = 1.8f }
        val posP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = posRed; strokeWidth = 2.5f }
        val negP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = negBlue; strokeWidth = 2.5f }

        val strings = wiring.pvStrings.take(3)
        val busX = x + w - 36f
        val startY = y + 72f
        val rowGap = if (strings.size <= 1) 0f else 48f
        if (strings.size > 1) {
            canvas.drawLine(busX, startY, busX, startY + (strings.size - 1) * rowGap, posP)
            canvas.drawLine(busX + 12f, startY + 12f, busX + 12f, startY + (strings.size - 1) * rowGap + 12f, negP)
        }
        strings.forEachIndexed { idx, count ->
            val cy = startY + idx * rowGap + 10f
            val shown = min(count, 5)
            val pw = min(38f, (w - 110f) / shown * 0.72f)
            val ph = 24f
            val gap = 10f
            val sx = x + 16f
            for (p in 0 until shown) {
                val px = sx + p * (pw + gap)
                canvas.drawRect(px, cy - ph / 2f, px + pw, cy + ph / 2f, pvFill)
                canvas.drawRect(px, cy - ph / 2f, px + pw, cy + ph / 2f, pvStroke)
                if (p < shown - 1) {
                    canvas.drawLine(px + pw, cy, px + pw + gap, cy, pvStroke)
                }
            }
            val endX = sx + (shown - 1) * (pw + gap) + pw
            canvas.drawLine(endX, cy - 4f, busX, cy - 4f, posP)
            canvas.drawLine(sx, cy + ph / 2f + 4f, busX + 12f, cy + ph / 2f + 4f, negP)
            canvas.drawText("S${idx + 1}: ${count}×${input.panelPowerWp}W", sx, cy - ph / 2f - 4f, subP)
        }
    }

    private fun drawPdfBatteryCombination(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        result: SolarSizingResult,
        emerald: Int,
        amber: Int,
        posRed: Int,
        negBlue: Int,
        textColor: Int,
        mutedColor: Int,
        borderColor: Int
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderColor; style = Paint.Style.STROKE; strokeWidth = 1.6f }
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), 10f, 10f, bg)
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), 10f, 10f, borderP)

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor; textSize = 15f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedColor; textSize = 13f }
        canvas.drawText("Combinaison Parc Batteries", x + 14f, y + 24f, titleP)
        canvas.drawText(
            "${result.totalBatteryCount} bat (${result.batterySeriesCount}S×${result.batteryParallelCount}P) • ${result.resolvedSystemVoltageV}V ${result.installedBatteryBankAh.roundToInt()}Ah",
            x + 14f, y + 43f, subP
        )

        val batStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emerald; style = Paint.Style.STROKE; strokeWidth = 2.2f }
        val linkP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amber; strokeWidth = 2.5f }
        val posP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = posRed; strokeWidth = 2.5f }
        val negP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = negBlue; strokeWidth = 2.5f }

        val branches = min(result.batteryParallelCount, 3)
        val series = min(result.batterySeriesCount, 4)
        val busL = x + 22f
        val busR = x + w - 26f
        val startY = y + 74f
        val rowGap = if (branches <= 1) 0f else 48f
        if (branches > 1) {
            canvas.drawLine(busL, startY + 10f, busL, startY + (branches - 1) * rowGap + 10f, posP)
            canvas.drawLine(busR, startY + 10f, busR, startY + (branches - 1) * rowGap + 10f, negP)
        }
        for (b in 0 until branches) {
            val cy = startY + b * rowGap + 10f
            val sx = busL + 16f
            val bw = min(46f, (busR - sx - 32f) / series * 0.72f)
            val bh = 24f
            val gap = 12f
            canvas.drawLine(busL, cy, sx, cy, posP)
            for (s in 0 until series) {
                val bx = sx + s * (bw + gap)
                canvas.drawRect(bx, cy - bh / 2f, bx + bw, cy + bh / 2f, batStroke)
                if (s < series - 1) {
                    canvas.drawLine(bx + bw, cy, bx + bw + gap, cy, linkP)
                }
            }
            val lastX = sx + (series - 1) * (bw + gap) + bw
            canvas.drawLine(lastX, cy, busR, cy, negP)
            canvas.drawText("B${b + 1}: ${result.batterySeriesCount}×${result.batteryUnitVoltageV}V", sx, cy - bh / 2f - 4f, subP)
        }
    }

    private fun fmt(value: Double, decimals: Int): String {
        return String.format(Locale.FRANCE, "%.${decimals}f", value)
    }

    private fun pdfSafe(text: String): String {
        return text
            .replace("↔", "<->")
            .replace("→", "->")
            .replace("≤", "<=")
            .replace("≥", ">=")
            .replace("₂", "2")
            .replace("–", "-")
            .replace("—", "-")
            .replace("’", "'")
    }
}
