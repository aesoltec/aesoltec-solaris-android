package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.domain.model.ApplianceItem
import com.example.domain.model.BatteryType
import com.example.domain.model.CableKind
import com.example.domain.model.ConsumptionInputMode
import com.example.domain.model.InstallationMode
import com.example.domain.model.IrradiationSource
import com.example.domain.model.LoadRegime
import com.example.domain.model.MeterPhase
import com.example.domain.model.OrientationPreset
import com.example.domain.model.ProjectStatus
import com.example.domain.model.SolarProjectInput
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
data class RemoteSolarProject(
    val cloudId: String,
    val userId: String,
    val input: SolarProjectInput,
    val serverUpdatedAtMs: Long
)

data class RemoteProjectsSnapshot(
    val projects: List<RemoteSolarProject>,
    val isFromCache: Boolean
)

class SolarFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : CloudProjectSyncDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("L'utilisateur doit être connecté avec Google avant d'accéder à Firestore.")
    }

    override fun observeProjects(userId: String): Flow<RemoteProjectsSnapshot> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Changement de compte détecté ; écoute Firestore annulée." }
        val path = "users/$uid/solar_projects"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("solar_projects")
                .snapshots()
                .map { querySnapshot ->
                    val items = querySnapshot.documents.mapNotNull { doc ->
                        parseDocument(doc, uid)
                    }
                    RemoteProjectsSnapshot(
                        projects = items,
                        isFromCache = querySnapshot.metadata.isFromCache
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun upsertProject(
        userId: String,
        cloudId: String,
        input: SolarProjectInput
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/solar_projects/$cloudId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Utilisateur connecté différent ; écriture annulée." }
            require(isValidCloudId(cloudId)) { "Identifiant cloud invalide." }
            val docRef = db.collection("users").document(uid)
                .collection("solar_projects").document(cloudId)
            docPath = docRef.path

            val exists = runCatching { docRef.get().await().exists() }
                .getOrDefault(input.lastSyncedAt > 0L)

            if (!exists) {
                docRef.set(toCreateMap(uid, input)).await()
            } else {
                docRef.update(toUpdateMap(input)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateProjectStatus(
        userId: String,
        cloudId: String,
        status: ProjectStatus,
        clientUpdatedAtMs: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/solar_projects/$cloudId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Utilisateur connecté différent ; mise à jour annulée." }
            require(isValidCloudId(cloudId)) { "Identifiant cloud invalide." }
            val docRef = db.collection("users").document(uid)
                .collection("solar_projects").document(cloudId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "clientUpdatedAtMs" to clientUpdatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteProject(userId: String, cloudId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/solar_projects/$cloudId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Utilisateur connecté différent ; suppression annulée." }
            require(isValidCloudId(cloudId)) { "Identifiant cloud invalide." }
            val docRef = db.collection("users").document(uid)
                .collection("solar_projects").document(cloudId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override fun observeProjectVersions(
        userId: String,
        cloudId: String,
        limit: Int
    ): Flow<List<SolarProjectVersion>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Changement de compte détecté ; écoute historique annulée." }
        require(isValidCloudId(cloudId)) { "Identifiant cloud invalide." }
        val path = "users/$uid/solar_projects/$cloudId/versions"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("solar_projects")
                .document(cloudId)
                .collection("versions")
                .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(limit.coerceIn(1, 50).toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parseVersionDocument(doc, uid, cloudId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun listProjectVersions(
        userId: String,
        cloudId: String,
        limit: Int
    ): Result<List<SolarProjectVersion>> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/solar_projects/$cloudId/versions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Utilisateur connecté différent ; lecture historique annulée." }
            require(isValidCloudId(cloudId)) { "Identifiant cloud invalide." }
            val colRef = db.collection("users").document(uid)
                .collection("solar_projects").document(cloudId)
                .collection("versions")
            path = colRef.path
            val snapshot = colRef
                .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(limit.coerceIn(1, 50).toLong())
                .get()
                .await()
            val versions = snapshot.documents.mapNotNull { doc ->
                parseVersionDocument(doc, uid, cloudId)
            }
            Result.success(versions)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override suspend fun saveProjectVersion(
        userId: String,
        cloudId: String,
        versionId: String,
        input: SolarProjectInput,
        reason: ProjectVersionReason,
        changeSummary: String,
        installedPeakPowerKwc: Double,
        panelCount: Int,
        annualConsumptionKwh: Double
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/solar_projects/$cloudId/versions/$versionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Utilisateur connecté différent ; écriture version annulée." }
            require(isValidCloudId(cloudId)) { "Identifiant projet cloud invalide." }
            require(isValidCloudId(versionId)) { "Identifiant de version invalide." }
            val docRef = db.collection("users").document(uid)
                .collection("solar_projects").document(cloudId)
                .collection("versions").document(versionId)
            docPath = docRef.path
            docRef.set(
                toVersionCreateMap(
                    userId = uid,
                    projectId = cloudId,
                    input = input,
                    reason = reason,
                    changeSummary = changeSummary,
                    installedPeakPowerKwc = installedPeakPowerKwc,
                    panelCount = panelCount,
                    annualConsumptionKwh = annualConsumptionKwh
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteProjectVersion(
        userId: String,
        cloudId: String,
        versionId: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/solar_projects/$cloudId/versions/$versionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Utilisateur connecté différent ; suppression version annulée." }
            require(isValidCloudId(cloudId)) { "Identifiant projet cloud invalide." }
            require(isValidCloudId(versionId)) { "Identifiant de version invalide." }
            val docRef = db.collection("users").document(uid)
                .collection("solar_projects").document(cloudId)
                .collection("versions").document(versionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun toSiteConfigMap(input: SolarProjectInput): Map<String, Any> {
        return mapOf(
            "zoneId" to input.zoneId.ifBlank { "fr_sud" }.take(64),
            "dailyHsp" to input.dailyHsp.coerceIn(0.5, 11.9),
            "dailyGhiKwhM2" to input.dailyGhiKwhM2?.coerceIn(0.5, 11.9),
            "optimalTiltDeg" to input.optimalTiltDeg?.coerceIn(0, 90),
            "monthlyHsp" to input.monthlyHsp.take(12),
            "irradiationSource" to input.irradiationSource.name,
            "latitude" to input.latitude?.coerceIn(-90.0, 90.0),
            "longitude" to input.longitude?.coerceIn(-180.0, 180.0),
            "orientation" to input.orientation.name,
            "panelPowerWp" to input.panelPowerWp.coerceIn(10, 2000),
            "panelAreaM2" to input.panelAreaM2.coerceIn(0.1, 10.0),
            "spacingMarginPercent" to input.spacingMarginPercent.coerceIn(0.0, 100.0),
            "customPr" to input.customPr?.coerceIn(0.1, 1.0)
        ).filterValues { it != null } as Map<String, Any>
    }

    private fun toSystemConfigMap(input: SolarProjectInput): Map<String, Any> {
        return mapOf(
            "loadRegime" to input.loadRegime.name,
            "consumptionInputMode" to input.consumptionInputMode.name,
            "annualConsumptionKwh" to input.annualConsumptionKwh.coerceAtLeast(0.0),
            "meterPhase" to input.meterPhase.name,
            "meterAmperageA" to input.meterAmperageA.coerceAtLeast(1),
            "meterLoadFactorPercent" to input.meterLoadFactorPercent.coerceIn(0.0, 100.0),
            "autonomyDays" to input.autonomyDays.coerceIn(1, 30),
            "batteryType" to input.batteryType.name,
            "systemVoltageV" to input.systemVoltageV.coerceIn(0, 1000),
            "batteryUnitVoltageV" to input.batteryUnitVoltageV.coerceIn(1, 100),
            "batteryUnitCapacityAh" to input.batteryUnitCapacityAh.coerceIn(1, 5000),
            "peakLoadWatts" to input.peakLoadWatts.coerceIn(0, 1000000),
            "pvToRegulatorDistanceM" to input.pvToRegulatorDistanceM.coerceIn(0.0, 500.0),
            "pvToRegulatorCableMm2" to input.pvToRegulatorCableMm2.coerceIn(0.5, 500.0),
            "pvCableKind" to input.pvCableKind.name,
            "regToBatteryDistanceM" to input.regToBatteryDistanceM.coerceIn(0.0, 500.0),
            "regToBatteryCableMm2" to input.regToBatteryCableMm2.coerceIn(0.5, 500.0),
            "regToBatteryCableKind" to input.regToBatteryCableKind.name
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun toFinanceConfigMap(input: SolarProjectInput): Map<String, Any> {
        return mapOf(
            "electricityRatePerKwh" to input.electricityRatePerKwh.coerceAtLeast(0.0),
            "feedInTariffPerKwh" to input.feedInTariffPerKwh.coerceAtLeast(0.0),
            "selfConsumptionPercent" to input.selfConsumptionPercent.coerceIn(0.0, 100.0),
            "customInstallationCost" to input.customInstallationCost?.coerceAtLeast(0.0),
            "subsidyAmount" to input.subsidyAmount.coerceAtLeast(0.0),
            "annualInflationPercent" to input.annualInflationPercent.coerceIn(0.0, 50.0),
            "annualMaintenanceCost" to input.annualMaintenanceCost.coerceAtLeast(0.0)
        ).filterValues { it != null } as Map<String, Any>
    }

    private fun toAppliancesList(appliances: List<ApplianceItem>): List<Map<String, Any>> {
        return appliances.take(50).map { item ->
            mapOf(
                "itemId" to item.id.take(64),
                "name" to item.name.take(120),
                "powerWatts" to item.powerWatts,
                "hoursPerDay" to item.hoursPerDay,
                "quantity" to item.quantity,
                "voltageV" to item.voltageV,
                "essential" to item.isEssential
            )
        }
    }

    private fun toCreateMap(userId: String, input: SolarProjectInput): Map<String, Any> {
        val safeName = input.name.trim().ifBlank { "Projet Solaire" }.take(120)
        val safeLocation = input.clientLocationName.trim().ifBlank { "Site non précisé" }.take(160)
        return mapOf(
            "userId" to userId,
            "name" to safeName,
            "clientLocationName" to safeLocation,
            "mode" to input.mode.name,
            "status" to input.status.name,
            "notes" to input.notes.take(2000),
            "siteConfig" to toSiteConfigMap(input),
            "systemConfig" to toSystemConfigMap(input),
            "financeConfig" to toFinanceConfigMap(input),
            "appliances" to toAppliancesList(input.appliances),
            "clientUpdatedAtMs" to input.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun toUpdateMap(input: SolarProjectInput): Map<String, Any> {
        val safeName = input.name.trim().ifBlank { "Projet Solaire" }.take(120)
        val safeLocation = input.clientLocationName.trim().ifBlank { "Site non précisé" }.take(160)
        return mapOf(
            "name" to safeName,
            "clientLocationName" to safeLocation,
            "mode" to input.mode.name,
            "status" to input.status.name,
            "notes" to input.notes.take(2000),
            "siteConfig" to toSiteConfigMap(input),
            "systemConfig" to toSystemConfigMap(input),
            "financeConfig" to toFinanceConfigMap(input),
            "appliances" to toAppliancesList(input.appliances),
            "clientUpdatedAtMs" to input.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun toVersionCreateMap(
        userId: String,
        projectId: String,
        input: SolarProjectInput,
        reason: ProjectVersionReason,
        changeSummary: String,
        installedPeakPowerKwc: Double,
        panelCount: Int,
        annualConsumptionKwh: Double
    ): Map<String, Any> {
        val safeName = input.name.trim().ifBlank { "Projet Solaire" }.take(120)
        val safeLocation = input.clientLocationName.trim().ifBlank { "Site non précisé" }.take(160)
        val safeSummary = changeSummary.trim().ifBlank { "Version sauvegardée" }.take(240)
        return mapOf(
            "userId" to userId,
            "projectId" to projectId,
            "snapshotReason" to reason.name,
            "changeSummary" to safeSummary,
            "name" to safeName,
            "clientLocationName" to safeLocation,
            "mode" to input.mode.name,
            "status" to input.status.name,
            "notes" to input.notes.take(2000),
            "siteConfig" to toSiteConfigMap(input),
            "systemConfig" to toSystemConfigMap(input),
            "financeConfig" to toFinanceConfigMap(input),
            "appliances" to toAppliancesList(input.appliances),
            "installedPeakPowerKwc" to installedPeakPowerKwc.coerceAtLeast(0.0),
            "panelCount" to panelCount.coerceAtLeast(0),
            "annualConsumptionKwh" to annualConsumptionKwh.coerceAtLeast(0.0),
            "clientUpdatedAtMs" to input.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp()
        )
    }

    private fun parseDocument(doc: DocumentSnapshot, expectedUserId: String): RemoteSolarProject? {
        val data = doc.data ?: return null
        val userId = data["userId"] as? String ?: expectedUserId
        if (userId != expectedUserId) return null

        val createdTs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val updatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val clientUpdatedAtMs = (data["clientUpdatedAtMs"] as? Number)?.toLong()
            ?: updatedTs?.toDate()?.time
            ?: System.currentTimeMillis()
        val createdAtMs = createdTs?.toDate()?.time ?: clientUpdatedAtMs
        val serverUpdatedAtMs = updatedTs?.toDate()?.time ?: clientUpdatedAtMs

        val input = parseProjectInputFromData(
            data = data,
            cloudId = doc.id,
            userId = userId,
            createdAtMs = createdAtMs,
            clientUpdatedAtMs = clientUpdatedAtMs
        )
        return RemoteSolarProject(
            cloudId = doc.id,
            userId = userId,
            input = input,
            serverUpdatedAtMs = serverUpdatedAtMs
        )
    }

    private fun parseVersionDocument(
        doc: DocumentSnapshot,
        expectedUserId: String,
        expectedProjectId: String
    ): SolarProjectVersion? {
        val data = doc.data ?: return null
        val userId = data["userId"] as? String ?: expectedUserId
        val projectId = data["projectId"] as? String ?: expectedProjectId
        if (userId != expectedUserId || projectId != expectedProjectId) return null

        val createdTs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val clientUpdatedAtMs = (data["clientUpdatedAtMs"] as? Number)?.toLong()
            ?: createdTs?.toDate()?.time
            ?: System.currentTimeMillis()
        val createdAtMs = createdTs?.toDate()?.time ?: clientUpdatedAtMs

        val input = parseProjectInputFromData(
            data = data,
            cloudId = projectId,
            userId = userId,
            createdAtMs = createdAtMs,
            clientUpdatedAtMs = clientUpdatedAtMs
        )
        val reason = enumOrDefault(data["snapshotReason"] as? String, ProjectVersionReason.MANUAL_SAVE)
        val summary = (data["changeSummary"] as? String).orEmpty().ifBlank {
            "${input.mode.shortLabel} • ${input.clientLocationName}"
        }
        val peakKwc = (data["installedPeakPowerKwc"] as? Number)?.toDouble() ?: 0.0
        val panels = (data["panelCount"] as? Number)?.toInt() ?: 0
        val annualKwh = (data["annualConsumptionKwh"] as? Number)?.toDouble() ?: input.annualConsumptionKwh

        return SolarProjectVersion(
            versionId = doc.id,
            projectId = projectId,
            userId = userId,
            snapshotReason = reason,
            changeSummary = summary,
            input = input,
            installedPeakPowerKwc = peakKwc,
            panelCount = panels,
            annualConsumptionKwh = annualKwh,
            createdAtMs = createdAtMs
        )
    }

    private fun parseProjectInputFromData(
        data: Map<String, Any>,
        cloudId: String,
        userId: String,
        createdAtMs: Long,
        clientUpdatedAtMs: Long
    ): SolarProjectInput {
        val site = data["siteConfig"] as? Map<*, *> ?: emptyMap<String, Any>()
        val sys = data["systemConfig"] as? Map<*, *> ?: emptyMap<String, Any>()
        val fin = data["financeConfig"] as? Map<*, *> ?: emptyMap<String, Any>()

        val monthlyHsp = (site["monthlyHsp"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toDouble() }
            ?.takeIf { it.size == 12 } ?: emptyList()

        val appliancesRaw = data["appliances"] as? List<*> ?: emptyList<Any>()
        val appliances = appliancesRaw.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            ApplianceItem(
                id = m["itemId"] as? String ?: java.util.UUID.randomUUID().toString(),
                name = m["name"] as? String ?: "Équipement",
                powerWatts = (m["powerWatts"] as? Number)?.toInt() ?: 100,
                hoursPerDay = (m["hoursPerDay"] as? Number)?.toDouble() ?: 1.0,
                quantity = (m["quantity"] as? Number)?.toInt() ?: 1,
                voltageV = (m["voltageV"] as? Number)?.toInt() ?: 230,
                isEssential = (m["essential"] as? Boolean) ?: true
            )
        }

        return SolarProjectInput(
            id = 0L,
            name = (data["name"] as? String).orEmpty().ifBlank { "Projet Solaire" },
            clientLocationName = (data["clientLocationName"] as? String).orEmpty().ifBlank { "Site non précisé" },
            mode = enumOrDefault(data["mode"] as? String, InstallationMode.GRID_TIED),
            status = enumOrDefault(data["status"] as? String, ProjectStatus.IN_PROGRESS),
            loadRegime = enumOrDefault(sys["loadRegime"] as? String, LoadRegime.AC_230V),
            consumptionInputMode = enumOrDefault(sys["consumptionInputMode"] as? String, ConsumptionInputMode.ANNUAL),
            annualConsumptionKwh = (sys["annualConsumptionKwh"] as? Number)?.toDouble() ?: 4800.0,
            appliances = appliances,
            meterPhase = enumOrDefault(sys["meterPhase"] as? String, MeterPhase.MONO),
            meterAmperageA = (sys["meterAmperageA"] as? Number)?.toInt() ?: 30,
            meterLoadFactorPercent = (sys["meterLoadFactorPercent"] as? Number)?.toDouble() ?: 10.0,
            zoneId = (site["zoneId"] as? String) ?: "fr_sud",
            dailyHsp = (site["dailyHsp"] as? Number)?.toDouble() ?: 4.65,
            dailyGhiKwhM2 = (site["dailyGhiKwhM2"] as? Number)?.toDouble(),
            optimalTiltDeg = (site["optimalTiltDeg"] as? Number)?.toInt(),
            monthlyHsp = monthlyHsp,
            irradiationSource = enumOrDefault(site["irradiationSource"] as? String, IrradiationSource.PRESET),
            latitude = (site["latitude"] as? Number)?.toDouble(),
            longitude = (site["longitude"] as? Number)?.toDouble(),
            orientation = enumOrDefault(site["orientation"] as? String, OrientationPreset.SOUTH_30),
            panelPowerWp = (site["panelPowerWp"] as? Number)?.toInt() ?: 450,
            panelAreaM2 = (site["panelAreaM2"] as? Number)?.toDouble() ?: 2.05,
            spacingMarginPercent = (site["spacingMarginPercent"] as? Number)?.toDouble() ?: 15.0,
            customPr = (site["customPr"] as? Number)?.toDouble(),
            autonomyDays = (sys["autonomyDays"] as? Number)?.toInt() ?: 3,
            batteryType = enumOrDefault(sys["batteryType"] as? String, BatteryType.LIFEPO4),
            systemVoltageV = (sys["systemVoltageV"] as? Number)?.toInt() ?: 48,
            batteryUnitVoltageV = (sys["batteryUnitVoltageV"] as? Number)?.toInt() ?: 12,
            batteryUnitCapacityAh = (sys["batteryUnitCapacityAh"] as? Number)?.toInt() ?: 150,
            peakLoadWatts = (sys["peakLoadWatts"] as? Number)?.toInt() ?: 2500,
            pvToRegulatorDistanceM = (sys["pvToRegulatorDistanceM"] as? Number)?.toDouble() ?: 10.0,
            pvToRegulatorCableMm2 = (sys["pvToRegulatorCableMm2"] as? Number)?.toDouble() ?: 6.0,
            pvCableKind = enumOrDefault(sys["pvCableKind"] as? String, CableKind.SOLAR_FLEX_H1Z2Z2),
            regToBatteryDistanceM = (sys["regToBatteryDistanceM"] as? Number)?.toDouble() ?: 1.5,
            regToBatteryCableMm2 = (sys["regToBatteryCableMm2"] as? Number)?.toDouble() ?: 25.0,
            regToBatteryCableKind = enumOrDefault(sys["regToBatteryCableKind"] as? String, CableKind.FLEXIBLE_CU),
            electricityRatePerKwh = (fin["electricityRatePerKwh"] as? Number)?.toDouble() ?: 0.25,
            feedInTariffPerKwh = (fin["feedInTariffPerKwh"] as? Number)?.toDouble() ?: 0.12,
            selfConsumptionPercent = (fin["selfConsumptionPercent"] as? Number)?.toDouble() ?: 65.0,
            customInstallationCost = (fin["customInstallationCost"] as? Number)?.toDouble(),
            subsidyAmount = (fin["subsidyAmount"] as? Number)?.toDouble() ?: 0.0,
            annualInflationPercent = (fin["annualInflationPercent"] as? Number)?.toDouble() ?: 3.0,
            annualMaintenanceCost = (fin["annualMaintenanceCost"] as? Number)?.toDouble() ?: 60.0,
            notes = (data["notes"] as? String).orEmpty(),
            createdAt = createdAtMs,
            updatedAt = clientUpdatedAtMs,
            cloudId = cloudId,
            ownerUserId = userId,
            lastSyncedAt = System.currentTimeMillis()
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return enumValues<T>().firstOrNull { it.name == raw } ?: default
    }

    companion object {
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
        fun isValidCloudId(id: String): Boolean = id.length in 1..128 && VALID_ID_REGEX.matches(id)
    }
}
