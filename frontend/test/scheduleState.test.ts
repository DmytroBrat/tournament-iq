import assert from 'node:assert/strict'
import test from 'node:test'

import {
  createScheduleState,
  reduceScheduleState,
  type ScheduleConfiguration,
  type SchedulePreview,
  type ScheduleProblem,
} from '../src/scheduling/state.ts'

const configuration: ScheduleConfiguration = {
  startDate: '2026-12-05',
  endDate: '2026-12-06',
  dailyStart: '09:00',
  dailyEnd: '17:00',
  zoneId: 'Europe/London',
  fieldIds: ['30000000-0000-4000-8000-000000000001'],
  matchDurationMinutes: 60,
  minimumRestMinutes: 30,
}

const preview: SchedulePreview = {
  configuration,
  registeredTeamIds: [
    '20000000-0000-4000-8000-000000000001',
    '20000000-0000-4000-8000-000000000002',
  ],
  matches: [{
    homeTeamId: '20000000-0000-4000-8000-000000000001',
    awayTeamId: '20000000-0000-4000-8000-000000000002',
    fieldId: '30000000-0000-4000-8000-000000000001',
    startsAt: '2026-12-05T09:00:00Z',
    endsAt: '2026-12-05T10:00:00Z',
  }],
  validation: { valid: true, violations: [] },
}

const repeatedViolations = [
  {
    code: 'TEAM_REST_VIOLATION',
    path: 'matches/1',
    teamId: '20000000-0000-4000-8000-000000000001',
  },
  {
    code: 'TEAM_REST_VIOLATION',
    path: 'matches/2',
    teamId: '20000000-0000-4000-8000-000000000001',
  },
] as const

const validationProblem: ScheduleProblem = {
  code: 'SCHEDULE_INVALID',
  detail: 'The proposed schedule is invalid.',
  violations: [...repeatedViolations],
}

test('configuration is ready to preview and loading guards duplicate preview actions', () => {
  const configured = createScheduleState(configuration)

  assert.equal(configured.phase, 'configure')
  assert.equal(configured.canPreview, true)
  assert.equal(configured.canSave, false)

  const loading = reduceScheduleState(configured, { type: 'previewStarted' })
  assert.equal(loading.phase, 'previewing')
  assert.equal(loading.canPreview, false)
  assert.equal(loading.canSave, false)
  assert.equal(reduceScheduleState(loading, { type: 'previewStarted' }), loading)
})

test('successful preview enables save and editing configuration invalidates it', () => {
  const loading = reduceScheduleState(createScheduleState(configuration), { type: 'previewStarted' })
  const ready = reduceScheduleState(loading, { type: 'previewSucceeded', preview })

  assert.equal(ready.phase, 'previewReady')
  assert.deepEqual(ready.preview, preview)
  assert.equal(ready.canSave, true)

  const changed = reduceScheduleState(ready, {
    type: 'configurationChanged',
    configuration: { ...configuration, minimumRestMinutes: 45 },
  })
  assert.equal(changed.phase, 'configure')
  assert.equal(changed.preview, null)
  assert.equal(changed.problem, null)
  assert.equal(changed.canPreview, true)
  assert.equal(changed.canSave, false)
})

test('save loading is single-shot and successful save exposes persisted matches', () => {
  const ready = reduceScheduleState(
    reduceScheduleState(createScheduleState(configuration), { type: 'previewStarted' }),
    { type: 'previewSucceeded', preview },
  )
  const saving = reduceScheduleState(ready, { type: 'saveStarted' })

  assert.equal(saving.phase, 'saving')
  assert.equal(saving.canPreview, false)
  assert.equal(saving.canSave, false)
  assert.equal(reduceScheduleState(saving, { type: 'saveStarted' }), saving)

  const saved = reduceScheduleState(saving, {
    type: 'saveSucceeded',
    matches: [{
      id: '40000000-0000-4000-8000-000000000001',
      homeTeam: { id: preview.matches[0].homeTeamId, name: 'Alpha' },
      awayTeam: { id: preview.matches[0].awayTeamId, name: 'Bravo' },
      field: { id: preview.matches[0].fieldId, name: 'Pitch' },
      startsAt: preview.matches[0].startsAt,
      endsAt: preview.matches[0].endsAt,
    }],
  })
  assert.equal(saved.phase, 'saved')
  assert.equal(saved.preview, null)
  assert.equal(saved.persistedMatches.length, 1)
  assert.equal(saved.canSave, false)
})

test('state conflict clears preview and blocks preview until workspace reload succeeds', () => {
  const ready = reduceScheduleState(
    reduceScheduleState(createScheduleState(configuration), { type: 'previewStarted' }),
    { type: 'previewSucceeded', preview },
  )
  const conflict: ScheduleProblem = {
    code: 'SCHEDULE_STATE_CONFLICT',
    reason: 'TOURNAMENT_STATE_CHANGED',
    detail: 'Tournament registrations changed. Reload before trying again.',
    violations: [],
  }

  const reloading = reduceScheduleState(ready, { type: 'stateConflict', problem: conflict })
  assert.equal(reloading.phase, 'reloading')
  assert.equal(reloading.preview, null)
  assert.equal(reloading.workspaceReloadRequired, true)
  assert.equal(reloading.canPreview, false)
  assert.equal(reloading.canSave, false)

  const editedWhileReloading = reduceScheduleState(reloading, {
    type: 'configurationChanged',
    configuration: { ...configuration, minimumRestMinutes: 45 },
  })
  assert.equal(editedWhileReloading.workspaceReloadRequired, true)
  assert.equal(editedWhileReloading.canPreview, false)
  assert.equal(reduceScheduleState(editedWhileReloading, { type: 'previewStarted' }), editedWhileReloading)

  const reloadProblem: ScheduleProblem = {
    code: 'WORKSPACE_RELOAD_FAILED',
    detail: 'Could not reload tournament state. Try again.',
    violations: [],
  }
  const reloadFailed = reduceScheduleState(editedWhileReloading, {
    type: 'workspaceReloadFailed',
    problem: reloadProblem,
  })
  assert.equal(reloadFailed.phase, 'reloadFailure')
  assert.equal(reloadFailed.workspaceReloadRequired, true)
  assert.deepEqual(reloadFailed.problem, reloadProblem)
  assert.equal(reloadFailed.canPreview, false)
  assert.equal(reloadFailed.canSave, false)
  assert.equal(reduceScheduleState(reloadFailed, { type: 'previewStarted' }), reloadFailed)

  const reloaded = reduceScheduleState(reloadFailed, { type: 'workspaceReloadSucceeded' })
  assert.equal(reloaded.phase, 'configure')
  assert.equal(reloaded.workspaceReloadRequired, false)
  assert.equal(reloaded.problem, null)
  assert.equal(reloaded.canPreview, true)
})

test('failed preview preserves repeated ordered violations without collapsing by code or team', () => {
  const loading = reduceScheduleState(createScheduleState(configuration), { type: 'previewStarted' })
  const failed = reduceScheduleState(loading, { type: 'previewFailed', problem: validationProblem })

  assert.equal(failed.phase, 'failure')
  assert.equal(failed.problem?.code, 'SCHEDULE_INVALID')
  assert.deepEqual(failed.problem?.violations, repeatedViolations)
  assert.equal(failed.problem?.violations.length, 2)
  assert.notEqual(failed.problem?.violations[0].path, failed.problem?.violations[1].path)
})
