import { useEffect, useReducer, useRef, useState } from 'react'
import { ApiError, api, type Match, type NamedResource, type ScheduleConfiguration, type ScheduleProblem } from '../api'
import { formatScheduleInstant, localDateKey, timeZone } from '../dates'
import { createScheduleState, reduceScheduleState } from '../scheduling/state'

type Props = {
  tournamentId: string
  teams: NamedResource[]
  fields: NamedResource[]
  onSaved: (matches: Match[]) => void
  onReload: (signal: AbortSignal) => Promise<void>
}

const messages: Record<string, string> = {
  INVALID_CONFIGURATION: 'Check the scheduling settings.',
  INSUFFICIENT_THEORETICAL_CAPACITY: 'Add fields or playing time to fit all matches.',
  PROVEN_INFEASIBLE: 'No schedule fits these constraints. Adjust the settings and try again.',
  SEARCH_LIMIT_EXHAUSTED: 'The search reached its limit. Try adding playing time or fields.',
}

const conflictMessages: Record<string, string> = {
  MATCH_SCHEDULE_EXISTS: 'This tournament already has a schedule.',
  TOURNAMENT_STATE_CHANGED: 'Tournament registrations changed. Generate a fresh preview after reloading.',
  LOCK_TIMEOUT: 'The tournament is busy. Try again after the workspace reloads.',
  DEADLOCK: 'A concurrent update interrupted the save. Try again after the workspace reloads.',
}

function toProblem(error: unknown): ScheduleProblem {
  if (error instanceof ApiError) {
    return { code: error.code, detail: error.message, reason: error.reason, violations: error.violations, fields: error.fields }
  }
  return { code: 'REQUEST_FAILED', detail: 'Something went wrong. Try again.', violations: [] }
}

export function ScheduleGenerator({ tournamentId, teams, fields, onSaved, onReload }: Props) {
  const [state, dispatch] = useReducer(reduceScheduleState, fields, (initialFields) => {
    const today = localDateKey(new Date())
    return createScheduleState({
      startDate: today, endDate: today, dailyStart: '09:00', dailyEnd: '18:00',
      zoneId: timeZone || 'UTC', fieldIds: initialFields.slice(0, 8).map(({ id }) => id),
      matchDurationMinutes: 60, minimumRestMinutes: 30,
    })
  })
  const pending = useRef(false)
  const active = useRef<AbortController | null>(null)
  const [conflict, setConflict] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    active.current = controller
    return () => controller.abort()
  }, [])
  const { configuration, preview, problem, phase } = state
  const busy = phase === 'previewing' || phase === 'saving' || phase === 'reloading'
  const names = new Map([...teams, ...fields].map(({ id, name }) => [id, name]))

  function change<K extends keyof ScheduleConfiguration>(key: K, value: ScheduleConfiguration[K]) {
    dispatch({ type: 'configurationChanged', configuration: { ...configuration, [key]: value } })
  }

  async function reload(signal: AbortSignal) {
    try {
      await onReload(signal)
      if (!signal.aborted) dispatch({ type: 'workspaceReloadSucceeded' })
    } catch {
      if (signal.aborted) return
      dispatch({ type: 'workspaceReloadFailed', problem: {
        code: 'WORKSPACE_RELOAD_FAILED', detail: 'Could not reload tournament state. Try again.', violations: [],
      } })
    }
  }

  async function submit(action: 'preview' | 'save') {
    const signal = active.current?.signal
    if (!signal || signal.aborted || pending.current
        || (action === 'preview' ? !state.canPreview : !state.canSave || !preview)) return
    pending.current = true
    setConflict('')
    dispatch({ type: action === 'preview' ? 'previewStarted' : 'saveStarted' })
    try {
      if (action === 'preview') {
        const result = await api.previewSchedule(tournamentId, configuration)
        if (!signal.aborted) dispatch({ type: 'previewSucceeded', preview: result })
      } else if (preview) {
        const matches = await api.saveSchedule(tournamentId, preview)
        if (signal.aborted) return
        dispatch({ type: 'saveSucceeded', matches })
        onSaved(matches)
      }
    } catch (error) {
      if (signal.aborted) return
      const failure = toProblem(error)
      if (failure.code === 'SCHEDULE_STATE_CONFLICT') {
        setConflict(conflictMessages[failure.reason ?? ''] ?? failure.detail)
        dispatch({ type: 'stateConflict', problem: failure })
        await reload(signal)
      } else {
        dispatch({ type: action === 'preview' ? 'previewFailed' : 'saveFailed', problem: failure })
      }
    } finally {
      pending.current = false
    }
  }

  async function retryReload() {
    const signal = active.current?.signal
    if (!signal || signal.aborted || pending.current) return
    pending.current = true
    dispatch({ type: 'workspaceReloadStarted' })
    try {
      await reload(signal)
    } finally {
      pending.current = false
    }
  }

  function fieldAccessibility(field: keyof ScheduleConfiguration) {
    return problem?.fields?.[field]
      ? { 'aria-invalid': true, 'aria-describedby': `schedule-error-${field}` }
      : {}
  }

  return <section className="schedule-generator" aria-labelledby="generate-heading">
    <h2 id="generate-heading">Generate a round-robin schedule</h2>
    <form className="entry-fields" onSubmit={(event) => { event.preventDefault(); void submit('preview') }}>
      <fieldset disabled={busy} className="generator-settings">
        <legend className="sr-only">Schedule settings</legend>
        <div className="generator-grid">
          <label className="form-field">First date
            <input type="date" required value={configuration.startDate} {...fieldAccessibility('startDate')}
              onChange={(event) => change('startDate', event.target.value)} />
          </label>
          <label className="form-field">Last date
            <input type="date" required min={configuration.startDate} value={configuration.endDate} {...fieldAccessibility('endDate')}
              onChange={(event) => change('endDate', event.target.value)} />
          </label>
          <label className="form-field">Daily start
            <input type="time" required value={configuration.dailyStart} {...fieldAccessibility('dailyStart')}
              onChange={(event) => change('dailyStart', event.target.value)} />
          </label>
          <label className="form-field">Daily end
            <input type="time" required value={configuration.dailyEnd} {...fieldAccessibility('dailyEnd')}
              onChange={(event) => change('dailyEnd', event.target.value)} />
          </label>
          <label className="form-field">Scheduling time zone
            <input required value={configuration.zoneId} placeholder="Europe/London" {...fieldAccessibility('zoneId')}
              onChange={(event) => change('zoneId', event.target.value)} />
          </label>
          <label className="form-field">Match length (minutes)
            <input type="number" min="1" required value={configuration.matchDurationMinutes || ''} {...fieldAccessibility('matchDurationMinutes')}
              onChange={(event) => change('matchDurationMinutes', event.target.valueAsNumber)} />
          </label>
          <label className="form-field">Minimum team rest (minutes)
            <input type="number" min="0" required {...fieldAccessibility('minimumRestMinutes')}
              value={Number.isNaN(configuration.minimumRestMinutes) ? '' : configuration.minimumRestMinutes}
              onChange={(event) => change('minimumRestMinutes', event.target.valueAsNumber)} />
          </label>
        </div>
        <fieldset className="generator-fields" {...fieldAccessibility('fieldIds')}>
          <legend>Playing fields</legend>
          {fields.map(({ id, name }) => <label key={id}>
            <input type="checkbox" checked={configuration.fieldIds.includes(id)}
              onChange={(event) => change('fieldIds', event.target.checked
                ? [...configuration.fieldIds, id]
                : configuration.fieldIds.filter((fieldId) => fieldId !== id))} />
            {name}
          </label>)}
        </fieldset>
      </fieldset>
      <div className="toolbar-actions">
        <button className="button secondary" type="submit" disabled={!state.canPreview || configuration.fieldIds.length === 0}>
          {phase === 'previewing' ? 'Generating…' : 'Preview schedule'}
        </button>
        <button className="button primary" type="button" disabled={!state.canSave} onClick={() => void submit('save')}>
          {phase === 'saving' ? 'Saving…' : 'Save schedule'}
        </button>
      </div>
    </form>
    {conflict && <p role="status">{conflict} {phase === 'reloading' && 'Reloading workspace…'}</p>}
    {problem && phase !== 'reloading' && <div className="form-error" role="alert">
      <p>{messages[problem.code] ?? problem.detail}</p>
      {problem.fields && <ul>{Object.entries(problem.fields).map(([field, message]) =>
        <li key={field} id={`schedule-error-${field}`}>{message}</li>)}</ul>}
      {problem.violations.length > 0 && <ul>
        {problem.violations.map((violation, index) => <li key={index}>
          {violation.code.toLowerCase().replaceAll('_', ' ')} ({violation.path})
          {violation.teamId && <> · {names.get(violation.teamId) ?? violation.teamId}</>}
          {violation.fieldId && <> · {names.get(violation.fieldId) ?? violation.fieldId}</>}
          {violation.startsAt && <> · <time dateTime={violation.startsAt}>{violation.startsAt}</time></>}
          {violation.endsAt && <> – <time dateTime={violation.endsAt}>{violation.endsAt}</time></>}
        </li>)}
      </ul>}
      {phase === 'reloadFailure' && <button className="button secondary" onClick={() => void retryReload()}>Reload workspace</button>}
    </div>}
    {preview && <div className="generator-preview">
      <h3>Schedule preview</h3>
      <p>{preview.matches.length} matches · {preview.configuration.zoneId}</p>
      <div className="generator-table-wrap">
        <table className="schedule-table" aria-label="Proposed matches">
          <thead><tr><th scope="col">Matchup</th><th scope="col">Field</th><th scope="col">Start</th><th scope="col">End</th></tr></thead>
          <tbody>{preview.matches.map((match) => <tr key={`${match.homeTeamId}/${match.awayTeamId}`}>
            <td>{names.get(match.homeTeamId) ?? match.homeTeamId} vs {names.get(match.awayTeamId) ?? match.awayTeamId}</td>
            <td>{names.get(match.fieldId) ?? match.fieldId}</td>
            <td><time dateTime={match.startsAt}>{formatScheduleInstant(match.startsAt, preview.configuration.zoneId)}</time></td>
            <td><time dateTime={match.endsAt}>{formatScheduleInstant(match.endsAt, preview.configuration.zoneId)}</time></td>
          </tr>)}</tbody>
        </table>
      </div>
    </div>}
  </section>
}
