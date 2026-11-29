import type { Match, ScheduleConfiguration, SchedulePreview, ScheduleProblem } from '../api'

export type { ScheduleConfiguration, SchedulePreview, ScheduleProblem } from '../api'

type Phase = 'configure' | 'previewing' | 'previewReady' | 'saving' | 'saved'
  | 'failure' | 'reloading' | 'reloadFailure'

type State = {
  phase: Phase
  configuration: ScheduleConfiguration
  preview: SchedulePreview | null
  problem: ScheduleProblem | null
  persistedMatches: Match[]
  workspaceReloadRequired: boolean
  canPreview: boolean
  canSave: boolean
}

type Action =
  | { type: 'configurationChanged'; configuration: ScheduleConfiguration }
  | { type: 'previewStarted' }
  | { type: 'previewSucceeded'; preview: SchedulePreview }
  | { type: 'previewFailed'; problem: ScheduleProblem }
  | { type: 'saveStarted' }
  | { type: 'saveSucceeded'; matches: Match[] }
  | { type: 'saveFailed'; problem: ScheduleProblem }
  | { type: 'stateConflict'; problem: ScheduleProblem }
  | { type: 'workspaceReloadStarted' }
  | { type: 'workspaceReloadSucceeded' }
  | { type: 'workspaceReloadFailed'; problem: ScheduleProblem }

function flags(state: Omit<State, 'canPreview' | 'canSave'>): State {
  return {
    ...state,
    canPreview: !state.workspaceReloadRequired &&
      (state.phase === 'configure' || state.phase === 'previewReady' || state.phase === 'failure'),
    canSave: state.phase === 'previewReady' && state.preview?.validation.valid === true,
  }
}

export function createScheduleState(configuration: ScheduleConfiguration): State {
  return flags({
    phase: 'configure', configuration, preview: null, problem: null,
    persistedMatches: [], workspaceReloadRequired: false,
  })
}

export function reduceScheduleState(state: State, action: Action): State {
  switch (action.type) {
    case 'configurationChanged':
      if (state.phase === 'previewing' || state.phase === 'saving' || state.phase === 'saved') return state
      return state.workspaceReloadRequired ? flags({ ...state, configuration: action.configuration })
        : createScheduleState(action.configuration)
    case 'previewStarted':
      return state.canPreview ? flags({ ...state, phase: 'previewing', preview: null, problem: null }) : state
    case 'previewSucceeded':
      return state.phase === 'previewing' ? flags({ ...state, phase: 'previewReady', preview: action.preview }) : state
    case 'previewFailed':
      return state.phase === 'previewing' ? flags({ ...state, phase: 'failure', problem: action.problem }) : state
    case 'saveStarted':
      return state.canSave ? flags({ ...state, phase: 'saving' }) : state
    case 'saveSucceeded':
      return state.phase === 'saving' ? flags({
        ...state, phase: 'saved', persistedMatches: action.matches, preview: null,
      }) : state
    case 'saveFailed':
      return state.phase === 'saving'
        ? flags({ ...state, phase: 'failure', preview: null, problem: action.problem }) : state
    case 'stateConflict':
      return flags({ ...state, phase: 'reloading', preview: null, problem: action.problem, workspaceReloadRequired: true })
    case 'workspaceReloadStarted':
      return state.phase === 'reloadFailure' ? flags({ ...state, phase: 'reloading' }) : state
    case 'workspaceReloadSucceeded':
      return state.workspaceReloadRequired ? createScheduleState(state.configuration) : state
    case 'workspaceReloadFailed':
      return state.workspaceReloadRequired ? flags({ ...state, phase: 'reloadFailure', problem: action.problem }) : state
  }
}
