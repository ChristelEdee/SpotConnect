package com.example.spotconnect.data.local

const val MIN_DAILY_STEP_GOAL = 1_000
const val MAX_DAILY_STEP_GOAL = 50_000
const val DAILY_STEP_GOAL_INCREMENT = 500

/** Checks the allowed range and increments before a goal is saved. */
fun isValidDailyStepGoal(value: Int): Boolean = value in MIN_DAILY_STEP_GOAL..MAX_DAILY_STEP_GOAL && value % DAILY_STEP_GOAL_INCREMENT == 0
