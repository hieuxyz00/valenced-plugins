import { ActionSheetActionCreators } from '@valenced/discord/actions'
import { Stores } from '@valenced/discord/flux'
import { lookupModule } from '@valenced/modules/finders'
import { withProps } from '@valenced/modules/finders/filters'
import { callNativeMethodSync } from '@valenced/modules/native'
import React, { useSyncExternalStore } from 'react'
import { Platform } from 'react-native'

declare module '@valenced/modules/native' {
	interface NativeMethods {
		'hieuxyz.server-discovery.setBackIntercept': [[enabled: boolean], null]
	}
}

let active = false
let previewOpen = false
const listeners = new Set<() => void>()
let resetTrackingState: (() => void) | undefined

export function setNativeBackIntercept(enabled: boolean): void {
	if (Platform.OS !== 'android') return
	try {
		callNativeMethodSync('hieuxyz.server-discovery.setBackIntercept', [enabled])
	} catch {}
}

function notifyListeners(): void {
	for (const listener of listeners) {
		try {
			listener()
		} catch {}
	}
}

interface DrawerModule {
	setHomeDrawerState?: (open: boolean) => void
}

interface SelectedGuildStoreType {
	getGuildId?: () => string | null | undefined
	addChangeListener?: (listener: () => void) => void
	removeChangeListener?: (listener: () => void) => void
}

function getDrawerModule(): DrawerModule | undefined {
	try {
		const [mod] = lookupModule(withProps<DrawerModule>('setHomeDrawerState'))
		if (typeof mod?.setHomeDrawerState === 'function') return mod
	} catch {}
	return undefined
}

export const DiscoveryState = {
	get isActive(): boolean {
		return active
	},
	get isPreviewOpen(): boolean {
		return previewOpen
	},
	setPreviewOpen(nextOpen: boolean): void {
		previewOpen = nextOpen
	},
	setActive(nextActive: boolean): void {
		if (active === nextActive) return
		active = nextActive
		if (!nextActive) {
			previewOpen = false
		}
		setNativeBackIntercept(nextActive)
		if (nextActive && resetTrackingState) {
			resetTrackingState()
		}
		notifyListeners()
	},
	handleBackPress(): boolean {
		if (previewOpen) {
			try {
				ActionSheetActionCreators.hideActionSheet('server-discovery-preview')
			} catch {}
			previewOpen = false
			return true
		}
		if (active) {
			DiscoveryState.setActive(false)
			DiscoveryState.openDrawer()
			return true
		}
		return false
	},
	subscribe(listener: () => void): () => void {
		listeners.add(listener)
		return () => {
			listeners.delete(listener)
		}
	},
	closeDrawer(): void {
		try {
			const mod = getDrawerModule()
			if (typeof mod?.setHomeDrawerState === 'function') {
				mod.setHomeDrawerState(false)
			}
		} catch {}
	},
	openDrawer(): void {
		try {
			const mod = getDrawerModule()
			if (typeof mod?.setHomeDrawerState === 'function') {
				mod.setHomeDrawerState(true)
			}
		} catch {}
	},
}

const getDiscoveryActiveSnapshot = (): boolean => DiscoveryState.isActive
const getDiscoveryActiveServerSnapshot = (): boolean => false

function isInsideReactRender(): boolean {
	const internals = React as unknown as {
		__CLIENT_INTERNALS_DO_NOT_USE_OR_WARN_USERS_THEY_CANNOT_UPGRADE?: {
			H?: unknown
		}
		__SECRET_INTERNALS_DO_NOT_USE_OR_YOU_WILL_BE_FIRED?: {
			ReactCurrentDispatcher?: { current?: unknown }
		}
	}
	return Boolean(
		internals?.__CLIENT_INTERNALS_DO_NOT_USE_OR_WARN_USERS_THEY_CANNOT_UPGRADE
			?.H ??
			internals?.__SECRET_INTERNALS_DO_NOT_USE_OR_YOU_WILL_BE_FIRED
				?.ReactCurrentDispatcher?.current,
	)
}

export function useDiscoveryActive(): boolean {
	if (!isInsideReactRender()) {
		return DiscoveryState.isActive
	}
	try {
		return useSyncExternalStore(
			DiscoveryState.subscribe,
			getDiscoveryActiveSnapshot,
			getDiscoveryActiveServerSnapshot,
		)
	} catch {
		return DiscoveryState.isActive
	}
}

export function initGuildChangeListener(
	cleanup: (...fns: Array<() => void>) => void,
): void {
	const guildStore = Stores.SelectedGuildStore as
		| SelectedGuildStoreType
		| undefined

	let lastGuildId = guildStore?.getGuildId?.() ?? null

	resetTrackingState = () => {
		lastGuildId = guildStore?.getGuildId?.() ?? null
	}

	const handleExitDiscovery = (): void => {
		if (DiscoveryState.isActive) {
			DiscoveryState.setActive(false)
		}
	}

	const handleStoreChange = (): void => {
		if (!DiscoveryState.isActive) return
		const currentGuildId = guildStore?.getGuildId?.() ?? null

		if (currentGuildId !== lastGuildId) {
			lastGuildId = currentGuildId
			handleExitDiscovery()
		}
	}

	try {
		guildStore?.addChangeListener?.(handleStoreChange)

		cleanup(() => {
			guildStore?.removeChangeListener?.(handleStoreChange)
			if (resetTrackingState) {
				resetTrackingState = undefined
			}
		})
	} catch {}
}
