package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.DailyLog
import com.example.data.model.UserProfile
import com.example.data.model.WeightLog
import com.example.data.model.WorkoutCategory
import com.example.data.model.WorkoutIntensity
import com.example.data.model.WorkoutLog
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FitnessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val docRef = userDoc(uid)
        emitAllWithErrorLogging(
            flow = docRef.snapshots().map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            },
            operationType = OperationType.GET,
            path = docRef.path,
            expectedUid = uid
        )
    }

    fun observeWorkouts(userId: String): Flow<List<WorkoutLog>> = flow {
        val uid = requireUserId(userId)
        val colRef = userDoc(uid).collection("workouts")
        emitAllWithErrorLogging(
            flow = colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WorkoutLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                },
            operationType = OperationType.LIST,
            path = colRef.path,
            expectedUid = uid
        )
    }

    fun observeDailyLogs(userId: String): Flow<List<DailyLog>> = flow {
        val uid = requireUserId(userId)
        val colRef = userDoc(uid).collection("dailyLogs")
        emitAllWithErrorLogging(
            flow = colRef.snapshots().map { snapshot ->
                snapshot.toObjects(DailyLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            },
            operationType = OperationType.LIST,
            path = colRef.path,
            expectedUid = uid
        )
    }

    fun observeWeightLogs(userId: String): Flow<List<WeightLog>> = flow {
        val uid = requireUserId(userId)
        val colRef = userDoc(uid).collection("weightLogs")
        emitAllWithErrorLogging(
            flow = colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WeightLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                },
            operationType = OperationType.LIST,
            path = colRef.path,
            expectedUid = uid
        )
    }

    private suspend fun <T> FlowCollector<T>.emitAllWithErrorLogging(
        flow: Flow<T>,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        emitAll(
            flow.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                    handleFirestoreError(exceptionToLog, operationType, path)
                }
                throw error
            }
        )
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        email: String?,
        photoUrl: String?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Athlete" }.take(80)
                val safeEmail = email?.trim()?.take(120)?.takeIf { it.isNotBlank() }
                val safePhoto = photoUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhoto,
                    "dailyStepGoal" to 10000L,
                    "dailyCalorieGoal" to 600L,
                    "dailyActiveMinutesGoal" to 45L,
                    "dailyWaterGoalMl" to 2500L,
                    "weeklyWorkoutGoal" to 4L,
                    "targetWeightKg" to 70.0,
                    "useMetric" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGoals(
        userId: String,
        displayName: String,
        dailyStepGoal: Int,
        dailyCalorieGoal: Int,
        dailyActiveMinutesGoal: Int,
        dailyWaterGoalMl: Int,
        weeklyWorkoutGoal: Int,
        targetWeightKg: Double,
        useMetric: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = displayName.trim().ifBlank { "Athlete" }.take(80)
            require(dailyStepGoal in 1000..100000) { "Step goal must be between 1,000 and 100,000" }
            require(dailyCalorieGoal in 100..10000) { "Calorie goal must be between 100 and 10,000" }
            require(dailyActiveMinutesGoal in 10..600) { "Active minutes goal must be between 10 and 600" }
            require(dailyWaterGoalMl in 500..10000) { "Hydration goal must be between 500 ml and 10,000 ml" }
            require(weeklyWorkoutGoal in 1..21) { "Weekly workout goal must be between 1 and 21" }
            require(targetWeightKg in 20.0..300.0) { "Target weight must be between 20 kg and 300 kg" }

            userDoc(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "dailyStepGoal" to dailyStepGoal.toLong(),
                    "dailyCalorieGoal" to dailyCalorieGoal.toLong(),
                    "dailyActiveMinutesGoal" to dailyActiveMinutesGoal.toLong(),
                    "dailyWaterGoalMl" to dailyWaterGoalMl.toLong(),
                    "weeklyWorkoutGoal" to weeklyWorkoutGoal.toLong(),
                    "targetWeightKg" to targetWeightKg,
                    "useMetric" to useMetric,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addWorkout(
        userId: String,
        title: String,
        category: WorkoutCategory,
        intensity: WorkoutIntensity,
        durationMinutes: Int,
        caloriesBurned: Int,
        distanceKm: Double?,
        notes: String?,
        dateKey: String
    ): Result<Unit> {
        val path = "users/$userId/workouts"
        return try {
            val uid = requireUserId(userId)
            val safeTitle = title.trim().take(80)
            require(safeTitle.isNotEmpty()) { "Workout title is required" }
            require(durationMinutes in 1..1440) { "Duration must be between 1 and 1440 minutes" }
            require(caloriesBurned in 0..10000) { "Calories must be between 0 and 10,000" }
            if (distanceKm != null) {
                require(distanceKm in 0.0..500.0) { "Distance must be between 0 and 500 km" }
            }
            val safeNotes = notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

            val docRef = userDoc(uid).collection("workouts").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "category" to category.name,
                "intensity" to intensity.name,
                "durationMinutes" to durationMinutes.toLong(),
                "caloriesBurned" to caloriesBurned.toLong(),
                "distanceKm" to distanceKm,
                "notes" to safeNotes,
                "dateKey" to dateKey,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkout(
        userId: String,
        workoutId: String,
        title: String,
        category: WorkoutCategory,
        intensity: WorkoutIntensity,
        durationMinutes: Int,
        caloriesBurned: Int,
        distanceKm: Double?,
        notes: String?
    ): Result<Unit> {
        val path = "users/$userId/workouts/$workoutId"
        return try {
            val uid = requireUserId(userId)
            require(workoutId.isNotBlank()) { "Workout ID cannot be blank" }
            val safeTitle = title.trim().take(80)
            require(safeTitle.isNotEmpty()) { "Workout title is required" }
            require(durationMinutes in 1..1440) { "Duration must be between 1 and 1440 minutes" }
            require(caloriesBurned in 0..10000) { "Calories must be between 0 and 10,000" }
            if (distanceKm != null) {
                require(distanceKm in 0.0..500.0) { "Distance must be between 0 and 500 km" }
            }
            val safeNotes = notes?.trim()?.take(500) ?: ""

            val updates = mutableMapOf<String, Any>(
                "title" to safeTitle,
                "category" to category.name,
                "intensity" to intensity.name,
                "durationMinutes" to durationMinutes.toLong(),
                "caloriesBurned" to caloriesBurned.toLong(),
                "notes" to safeNotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (distanceKm != null) {
                updates["distanceKm"] = distanceKm
            }

            userDoc(uid).collection("workouts").document(workoutId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkout(userId: String, workoutId: String): Result<Unit> {
        val path = "users/$userId/workouts/$workoutId"
        return try {
            val uid = requireUserId(userId)
            require(workoutId.isNotBlank()) { "Workout ID cannot be blank" }
            userDoc(uid).collection("workouts").document(workoutId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustDailyWater(userId: String, dateKey: String, deltaMl: Int): Result<Unit> {
        return updateDailyLogField(userId, dateKey) { currentWater, currentSteps ->
            val nextWater = (currentWater + deltaMl).coerceIn(0, 20000)
            nextWater to currentSteps
        }
    }

    suspend fun adjustDailySteps(userId: String, dateKey: String, deltaSteps: Int): Result<Unit> {
        return updateDailyLogField(userId, dateKey) { currentWater, currentSteps ->
            val nextSteps = (currentSteps + deltaSteps).coerceIn(0, 200000)
            currentWater to nextSteps
        }
    }

    suspend fun setDailySteps(userId: String, dateKey: String, newSteps: Int): Result<Unit> {
        return updateDailyLogField(userId, dateKey) { currentWater, _ ->
            currentWater to newSteps.coerceIn(0, 200000)
        }
    }

    private suspend fun updateDailyLogField(
        userId: String,
        dateKey: String,
        transform: (currentWater: Int, currentSteps: Int) -> Pair<Int, Int>
    ): Result<Unit> {
        val path = "users/$userId/dailyLogs/$dateKey"
        return try {
            val uid = requireUserId(userId)
            require(dateKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Invalid date key" }
            val docRef = userDoc(uid).collection("dailyLogs").document(dateKey)

            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    val (water, steps) = transform(0, 0)
                    tx.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "dateKey" to dateKey,
                            "steps" to steps.toLong(),
                            "waterMl" to water.toLong(),
                            "manualActiveMinutes" to 0L,
                            "manualCalories" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val curWater = (snap.getLong("waterMl") ?: 0L).toInt()
                    val curSteps = (snap.getLong("steps") ?: 0L).toInt()
                    val (nextWater, nextSteps) = transform(curWater, curSteps)
                    tx.update(
                        docRef,
                        mapOf(
                            "waterMl" to nextWater.toLong(),
                            "steps" to nextSteps.toLong(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addWeightLog(
        userId: String,
        weightKg: Double,
        dateKey: String,
        note: String?
    ): Result<Unit> {
        val path = "users/$userId/weightLogs"
        return try {
            val uid = requireUserId(userId)
            require(weightKg in 20.0..350.0) { "Weight must be between 20 kg and 350 kg" }
            val safeNote = note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
            val docRef = userDoc(uid).collection("weightLogs").document()
            val payload = mapOf(
                "userId" to uid,
                "weightKg" to weightKg,
                "dateKey" to dateKey,
                "note" to safeNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWeightLog(userId: String, logId: String): Result<Unit> {
        val path = "users/$userId/weightLogs/$logId"
        return try {
            val uid = requireUserId(userId)
            require(logId.isNotBlank()) { "Log ID cannot be blank" }
            userDoc(uid).collection("weightLogs").document(logId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
