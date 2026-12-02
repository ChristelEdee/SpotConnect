# Counting steps

How Home's step count is worked out from the phone's sensors, and why it behaves the way it does.
The code is in `data/steps/`; the screen state is `ui/steps/StepCountState.kt`.

## Two sensors

| Sensor | What it gives | Used for |
|---|---|---|
| Step counter (`TYPE_STEP_COUNTER`) | the total since the phone was turned on; exact, but many phones only report it after several steps or seconds | the count that is saved |
| Step detector (`TYPE_STEP_DETECTOR`) | one event per step, almost straight away; not exact | moving the number on screen early |

`LiveStepTotal` puts them together. A detected step is shown on top of the saved count as pending.
When the counter's next reading arrives, the steps it adds use up the pending ones first, so a step
is never counted twice and the number never jumps backwards. Only the counter's total is saved
(to the `step_tracking_<uid>` preferences and the `daily_activity` table), so Social and the
daily totals only ever see exact counts. Phones without a detector just wait for the counter.

Both sensors are registered with no batching while Home is on screen, and only while it is.

## The first reading of the day

The counter only knows steps since the phone was turned on, so the very first reading has nothing
to compare with:

- **The phone was turned on today:** every step on the counter was taken today, so they all count.
- **It was turned on earlier:** some of those steps may be from other days. Counting starts at 0,
  and Home says "Counted since 2:14 PM" so a low number isn't mistaken for the whole day.

Until a reading for today exists, Home says it is waiting for the step counter instead of showing
a 0 that looks stuck. On most phones the counter answers as soon as it is registered; on the rest,
the first step does it.

After that, readings are compared with the last one: the counter going down means the phone was
restarted, and a new date starts a new day at midnight.

## One file per account

Each account keeps its own `step_tracking_<uid>` file. With one shared file, a second account on
the same phone started from the first account's count and was credited with their steps.

## Tests

`DailyStepCalculatorTest` (first readings, partial days, midnight, restarts, limits),
`LiveStepTotalTest` (no double counting, no going backwards, a new day) and
`StepCounterRepositoryTest` (fake sensors through to what Home shows and what is saved, including
closing and reopening) run with `:app:testDebugUnitTest`. `HomeScreenTest` covers the waiting
message and the "Counted since" note on a device. A real phone is still needed to judge how fast
a particular model's sensors report.
