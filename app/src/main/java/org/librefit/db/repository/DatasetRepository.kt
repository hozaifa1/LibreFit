/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Copyright (c) 2025-2026. The LibreFit Contributors
 *
 * LibreFit is subject to additional terms covering author attribution and trademark usage;
 * see the ADDITIONAL_TERMS.md and TRADEMARK_POLICY.md files in the project root.
 */

package org.librefit.db.repository

import android.content.Context
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.librefit.R
import org.librefit.db.dao.DatasetDao
import org.librefit.db.dao.WorkoutDao
import org.librefit.db.entity.ExerciseDC
import org.librefit.db.entity.Workout
import org.librefit.db.entity.Exercise
import org.librefit.db.entity.Set
import org.librefit.db.relations.WorkoutWithExercisesAndSets
import org.librefit.db.relations.ExerciseWithSets
import org.librefit.enums.WorkoutState
import org.librefit.enums.SetMode
import org.librefit.di.qualifiers.ApplicationScope
import org.librefit.ui.models.UiExerciseDC
import org.librefit.ui.models.mappers.toUi
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository class to provide `res/raw/exercises.json` as a [List] of [ExerciseDC].
 *
 * This class serves as a mediator between [DatasetDao] and the
 * application, providing a clean API for data access.
 *
 *
 * @param datasetDao The [DatasetDao] instance used to access the dataset from the database.
 * @param applicationScope A long-lived coroutine on the application scope in order to update the dataset.
 * @property dataset It provides the latest dataset saved in Room
 */
@Singleton
class DatasetRepository @Inject constructor(
    private val datasetDao: DatasetDao,
    private val workoutDao: WorkoutDao,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
    private val userPreferencesRepository: UserPreferencesRepository,
    @param:ApplicationContext private val context: Context
) {
    val dataset: StateFlow<List<UiExerciseDC>> = datasetDao.getDataset()
        .map { dataset -> dataset.map { it.toUi() } }
        .stateIn(
            scope = applicationScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    fun updateDatasetOnAppUpdate() {
        applicationScope.launch(Dispatchers.IO) {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val currentVersion =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode else pInfo.versionCode.toLong()
            val pastVersion = userPreferencesRepository.pastVersionCode.value

            // Update dataset only on app update
            if (pastVersion != currentVersion) {
                val jsonFile =
                    context.resources.openRawResource(R.raw.exercises).bufferedReader().use {
                        it.readText()
                    }

                val json = Json

                // All entries of all enums must be annotated with @SerialName with its corresponding value in json file
                val exercises = json.decodeFromString<List<ExerciseDC>>(jsonFile)

                // Set the dataset into the database using the DAO
                datasetDao.setDataset(exercises)

                // Seed Hozaifa Routines
                seedHozaifaRoutines()

                // Save version
                userPreferencesRepository.savePastVersionCode(currentVersion)
            }
        }
    }

    private suspend fun seedHozaifaRoutines() {
        val routines = workoutDao.getWorkoutsWithExercisesAndSetsByState(WorkoutState.ROUTINE).first()
        if (routines.any { it.workout.title.contains("Lower Body Strength") }) {
            return
        }

        // SAT
        createRoutine(
            "Sat: Lower Body Strength + Hypertrophy",
            "**Duration:** 75-85 min | Heaviest day of the week\n**Niyyah:** \"Allahumma inni as'aluka quwwatan fi badani li-ta'atik\" - O Allah, I ask You for strength in my body for Your obedience.",
            listOf(
                Triple("Box_Jump_Multiple_Response", "**Muscles:** Legs, explosive power, basketball vertical\n**How to do it:** Use a 30-40 cm box. Bend knees, swing arms back, explode forward/upward. Land with BOTH feet simultaneously, knees bent. Stick the landing for 1 full second. Step down safely.\n**Common mistakes:** Landing with straight knees (injury risk), chasing max height too soon.", Pair(90, 4) to 3),
                Triple("Barbell_Squat", "**Muscles:** Quads, glutes, hamstrings, core (Hypertrophy focus)\n**How to do it:** Bar across upper traps. Feet shoulder-width, toes 15-30° out. Brace core hard. Initiate by pushing knees out and hips back. Descend until thighs are parallel. Drive back up.\n**Common mistakes:** Knees caving inward, heels rising, lower back rounding (butt wink).", Pair(150, 4) to 6),
                Triple("Split_Squat_with_Dumbbells", "**Muscles:** Quads, glutes, balance (Fixes leg asymmetry)\n**How to do it:** Top of one foot on a bench behind you. DB in each hand. Lower back knee straight down, stopping 2-3 cm from the floor. Drive through front heel.\n**Common mistakes:** Torso leaning forward excessively, front foot too close to bench.", Pair(90, 3) to 8),
                Triple("Romanian_Deadlift", "**Muscles:** Hamstrings, glutes, lower back\n**How to do it:** Slight knee bend. Push hips backward (hinge) until you feel a strong hamstring stretch. Keep back flat. Drive hips forward to return.\n**Common mistakes:** Squatting instead of hinging, bar drifting away from legs, rounding lower back.", Pair(90, 3) to 8),
                Triple("Leg_Extensions", "**Muscles:** Quads (Pure Hypertrophy Isolation)\n**How to do it:** Sit with back flat against pad. Extend legs fully, squeezing quads hard at the top for 1 second. Lower with a slow, 3-second eccentric.\n**Common mistakes:** Swinging the weight, rushing the eccentric phase.", Pair(60, 3) to 12),
                Triple("Standing_Calf_Raises", "**Muscles:** Calves, ankle stability\n**How to do it:** Stand on a step edge. Lower heels for a full stretch, rise onto toes as high as possible. Pause 1 sec at the top.\n**Common mistakes:** Bouncing at the bottom, partial range of motion.", Pair(60, 3) to 12),
                Triple("Hanging_Leg_Raise", "**Muscles:** Core spinal flexion\n**How to do it:** Hang from pull-up bar. Brace core, draw knees to chest with control. Lower slowly.\n**Common mistakes:** Swinging the body to use momentum.", Pair(45, 3) to 10)
            )
        )

        // SUN
        createRoutine(
            "Sun: Upper Push/Pull + Biceps",
            "**Duration:** 75-85 min | Muscle building & ceiling-fan weakness correction",
            listOf(
                Triple("Dumbbell_Bench_Press", "**Muscles:** Chest, front deltoid, triceps\n**How to do it:** Lie flat. Palms facing each other (neutral grip protects shoulders). Press upward until arms are nearly extended. Lower with control.\n**Common mistakes:** Elbows flared to 90 degrees, excessive lower back arch.", Pair(90, 4) to 8),
                Triple("Weighted_Pull_Ups", "**Muscles:** Lats, biceps, rhomboids\n**How to do it:** Strict form. Dead hang start, drive elbows down and back, chin over bar, controlled descent.\n**Common mistakes:** Kipping/swinging, not reaching full extension at the bottom.", Pair(90, 4) to 6),
                Triple("Landmine_Linear_Jammer", "**Muscles:** Scapular control, core anti-rotation, overhead stability\n**How to do it:** Wedge barbell in a corner. Right knee on floor, left foot forward. Press barbell diagonally upward with right hand. Torso stays completely vertical.\n**Common mistakes:** Leaning backward to press, torso rotating.", Pair(90, 3) to 8),
                Triple("Seated_Cable_Rows", "**Muscles:** Mid back, lats, rhomboids (Hypertrophy focus)\n**How to do it:** Retract shoulder blades first, then pull handle to stomach. Hold 1 sec at the back. Return with a stretch.\n**Common mistakes:** Rounding lower back to lean forward, rocking the torso.", Pair(75, 3) to 10),
                Triple("Incline_Dumbbell_Curl", "**Muscles:** Biceps (Long head focus for maximum growth)\n**How to do it:** Set bench to 45-60 degree incline. Sit back, let arms hang straight down to get a deep stretch. Curl weights up with palms supinated (facing up).\n**Common mistakes:** Swinging elbows forward to cheat the weight up.", Pair(60, 3) to 10),
                Triple("Pushups", "**Muscles:** Serratus anterior, chest (Direct scapular strengthener)\n**How to do it:** Standard push-up. At the top, push chest further away from floor, rounding upper back slightly to spread shoulder blades.\n**Common mistakes:** Skipping the protraction (\"plus\") at the top.", Pair(60, 3) to 10),
                Triple("Triceps_Pushdown", "**Muscles:** Triceps\n**How to do it:** Tuck elbows tightly to sides. Push rope downward, spread handles at bottom.\n**Common mistakes:** Letting elbows drift forward and up.", Pair(60, 3) to 12)
            )
        )

        // TUE
        createRoutine(
            "Tue: Full Body Functional, Core & Carries",
            "**Duration:** 70-80 min | Athleticism, Grip, and Functional Hypertrophy",
            listOf(
                Triple("Standing_Long_Jump", "**Muscles:** Legs, horizontal power\n**How to do it:** Bend knees, swing arms back, explode forward. Land softly on both feet.", Pair(90, 3) to 3),
                Triple("Trap_Bar_Deadlift", "**Muscles:** Glutes, hamstrings, back, grip (Real-world strength)\n**How to do it:** Hinge at hips, grip weight. Brace core. Push the floor away to stand up. Squeeze glutes at top.\n**Common mistakes:** Rounding the lower back, jerking the weight off the floor.", Pair(120, 4) to 6),
                Triple("Push_Press", "**Muscles:** Shoulders, legs, power\n**How to do it:** Quarter-dip with the legs, forcefully reverse to drive DBs overhead.\n**Common mistakes:** Dipping too deep, pressing with arms before legs drive.", Pair(90, 3) to 8),
                Triple("Hammer_Curls", "**Muscles:** Brachialis, forearm, biceps\n**How to do it:** Neutral grip (thumbs forward). Curl both DBs up, elbows pinned to sides.\n**Common mistakes:** Swinging the body.", Pair(60, 3) to 10),
                Triple("Face_Pull", "**Muscles:** Rear delts, rotator cuff (Posture insurance)\n**How to do it:** Pull rope toward face, elbows flare OUT and UP (higher than shoulders).\n**Common mistakes:** Pulling to the chin with elbows down.", Pair(60, 3) to 15),
                Triple("Crunches", "McGill Big-3 Core Block: Modified Curl-Up. One knee bent, hands under lower back. Lift head/shoulders slightly. Hold 8-sec per rep.", Pair(0, 3) to 6),
                Triple("Plank", "McGill Big-3 Core Block: Side Plank. Straight diagonal line from head to feet. Hold 30-40 sec/side.", Pair(0, 3) to 1),
                Triple("Superman", "McGill Big-3 Core Block: Bird-Dog (Alternative). Extend opposite arm/leg. Zero spinal movement. Hold 8-sec per rep.", Pair(0, 3) to 6),
                Triple("Farmers_Walk", "**Muscles:** Grip, traps, core stiffness\n**How to do it:** Heavy DB in each hand. Stand tall, shoulders back/down. Walk 40m with perfect posture.", Pair(75, 3) to 1)
            )
        )

        // WED/THU
        createRoutine(
            "Wed/Thu: Basketball or HIIT Backup",
            "**Conditioning day - No heavy lifting needed**\nOption A - Basketball (Primary)\nOption B - HIIT Backup (If court is unavailable) - Bodyweight + DB Conditioning Circuit (20 min AMRAP)",
            listOf(
                Triple("One-Arm_Kettlebell_Swings", "DB Swings (KB style)", Pair(0, 1) to 10),
                Triple("Freehand_Jump_Squat", "Burpees / Jump Squats", Pair(0, 1) to 10),
                Triple("Goblet_Squat", "DB Goblet Squats", Pair(0, 1) to 10),
                Triple("Wind_Sprints", "200m shuttle run (or 30 sec high knees)", Pair(0, 1) to 1)
            )
        )
    }

    private suspend fun createRoutine(title: String, notes: String, exercisesData: List<Triple<String, String, Pair<Pair<Int, Int>, Int>>>) {
        val workout = Workout(title = title, notes = notes, state = WorkoutState.ROUTINE)
        val exercisesWithSets = exercisesData.mapIndexed { index, data ->
            val exerciseIdDC = data.first
            val exNotes = data.second
            val restTime = data.third.first.first
            val setsCount = data.third.first.second
            val reps = data.third.second
            
            val exercise = Exercise(
                idExerciseDC = exerciseIdDC,
                notes = exNotes,
                restTime = restTime,
                position = index
            )
            val sets = List(setsCount) { Set(reps = reps) }
            ExerciseWithSets(exercise = exercise, sets = sets)
        }
        
        workoutDao.addWorkoutWithExercisesAndSets(
            WorkoutWithExercisesAndSets(workout = workout, exercisesWithSets = exercisesWithSets)
        )
    }

    val customExercises = datasetDao.getCustomExercises()

    suspend fun upsertExercise(exerciseDC: ExerciseDC) {
        datasetDao.upsertExercise(exerciseDC)
    }

    suspend fun deleteExercise(exerciseDC: ExerciseDC) {
        datasetDao.deleteExercise(exerciseDC)
    }

    suspend fun getExerciseFromId(id: String): UiExerciseDC? {
        return datasetDao.getExerciseFromId(id)?.toUi()
    }

    fun getExerciseFlowFromId(id: String): Flow<UiExerciseDC?> {
        return datasetDao.getExerciseFlowFromId(id).map { it?.toUi() }
    }
}