import Page from '@valenced/components/Page'
import TableRowAssetIcon from '@valenced/components/TableRowAssetIcon'
import { AlertActionCreators } from '@valenced/discord/actions'
import { Design } from '@valenced/discord/design'
import { useCallback, useEffect, useState } from 'react'
import { Platform, ScrollView } from 'react-native'
import { reloadDiscordApp } from '../../../shared/native'
import {
	showErrorToast,
	showInfoToast,
	showSuccessToast,
} from '../../../shared/toast'
import {
	getFontsStatus,
	isLibSafAvailable,
	removeFontOverride,
	retryAllFonts,
	retryFont,
	uploadFontOverride,
} from './native'
import type { FontSource, FontStatus, FontsStatusResponse } from './types'

function formatBytes(bytes: number): string {
	if (bytes <= 0) return '0 B'
	if (bytes < 1024) return `${bytes} B`
	return `${(bytes / 1024).toFixed(1)} KB`
}

function getSourceLabel(source: FontSource): string {
	switch (source) {
		case 'override':
			return 'Custom Override'
		case 'official':
			return 'Official Pack'
		case 'downloaded':
			return 'Downloaded'
		case 'missing':
			return 'Missing'
	}
}

function getSourceIcon(source: FontSource): string {
	switch (source) {
		case 'override':
			return 'UploadIcon'
		case 'official':
			return 'CircleCheckIcon'
		case 'downloaded':
			return 'DownloadIcon'
		case 'missing':
			return 'WarningIcon'
	}
}

export default function SettingsComponent() {
	const { AlertActionButton, AlertModal, Stack, TableRow, TableRowGroup } =
		Design
	const [status, setStatus] = useState<FontsStatusResponse | null>(null)
	const [loading, setLoading] = useState(true)
	const [busyFont, setBusyFont] = useState<string | null>(null)
	const [busyAll, setBusyAll] = useState(false)

	const refresh = useCallback(async () => {
		if (Platform.OS !== 'android') {
			setLoading(false)
			return
		}
		setLoading(true)
		try {
			const res = await getFontsStatus()
			setStatus(res)
		} finally {
			setLoading(false)
		}
	}, [])

	useEffect(() => {
		void refresh()
	}, [refresh])

	const replaceFontInState = useCallback((updated: FontStatus | undefined) => {
		if (!updated) return
		setStatus(prev => {
			if (!prev) return prev
			return {
				...prev,
				fonts: prev.fonts.map(item =>
					item.fileName === updated.fileName ? updated : item,
				),
			}
		})
	}, [])

	const handleRetrySingle = useCallback(
		async (font: FontStatus) => {
			if (busyFont || busyAll) return
			setBusyFont(font.fileName)
			showInfoToast(`Downloading ${font.displayName}...`)
			try {
				const res = await retryFont(font.fileName)
				if (res?.font) replaceFontInState(res.font)
				if (res?.ok) {
					showSuccessToast(`Updated ${font.displayName}`)
				} else {
					showErrorToast(res?.error || `Failed to download ${font.displayName}`)
				}
			} finally {
				setBusyFont(null)
			}
		},
		[busyAll, busyFont, replaceFontInState],
	)

	const handleUploadOverride = useCallback(
		async (font: FontStatus) => {
			if (busyFont || busyAll) return
			setBusyFont(font.fileName)
			try {
				const res = await uploadFontOverride(font.fileName)
				if (res?.cancelled) return
				if (res?.font) replaceFontInState(res.font)
				if (res?.ok) {
					showSuccessToast(
						`Saved override for ${font.displayName}. Reload app to apply.`,
					)
				} else {
					showErrorToast(res?.error || `Failed to upload ${font.displayName}`)
				}
			} finally {
				setBusyFont(null)
			}
		},
		[busyAll, busyFont, replaceFontInState],
	)

	const handleRemoveOverride = useCallback(
		async (font: FontStatus) => {
			if (busyFont || busyAll) return
			setBusyFont(font.fileName)
			try {
				const res = await removeFontOverride(font.fileName)
				if (res?.font) replaceFontInState(res.font)
				if (res?.ok) {
					showSuccessToast(`Removed override for ${font.displayName}`)
				} else {
					showErrorToast(`Failed to remove override for ${font.displayName}`)
				}
			} finally {
				setBusyFont(null)
			}
		},
		[busyAll, busyFont, replaceFontInState],
	)

	const handleRetryAll = useCallback(
		async (force: boolean) => {
			if (busyAll || busyFont) return
			setBusyAll(true)
			showInfoToast(
				force ? 'Re-downloading all fonts...' : 'Downloading missing fonts...',
			)
			try {
				const res = await retryAllFonts(force)
				if (res?.fonts) {
					setStatus(prev =>
						prev ? { ...prev, fonts: res.fonts ?? prev.fonts } : prev,
					)
				} else {
					await refresh()
				}
				if (!res) {
					showErrorToast('Native font bridge unavailable')
				} else if (res.ok) {
					showSuccessToast(`Fonts ready (${res.count}/${res.total})`)
				} else {
					showErrorToast(
						`${res.count}/${res.total} ready (${res.failed} failed)`,
					)
				}
			} finally {
				setBusyAll(false)
			}
		},
		[busyAll, busyFont, refresh],
	)

	const confirmRedownloadAll = useCallback(() => {
		const key = 'display-name-fonts-redownload'
		const actions = [
			<AlertActionButton
				key="confirm"
				text="Re-download All"
				variant="primary"
				onPress={() => {
					AlertActionCreators.dismissAlert(key)
					void handleRetryAll(true)
				}}
			/>,
			<AlertActionButton
				key="cancel"
				text="Cancel"
				variant="secondary"
				onPress={() => AlertActionCreators.dismissAlert(key)}
			/>,
		]
		AlertActionCreators.openAlert(
			key,
			<AlertModal
				title="Re-download All Fonts"
				content="Downloads every font from source URLs and normalizes metrics to match Discord. Official Play Asset Delivery fonts and custom overrides take priority over downloaded files."
				actions={actions}
			/>,
		)
	}, [AlertActionButton, AlertModal, handleRetryAll])

	const hasSaf = isLibSafAvailable()

	const openFontModal = useCallback(
		(font: FontStatus) => {
			const key = `display-name-font-${font.fileName}`
			const metricsText =
				font.source === 'official'
					? 'Official Discord metrics'
					: font.source === 'override'
						? 'Custom file (unmodified)'
						: font.source === 'downloaded'
							? font.metricsNormalized
								? 'Normalized to Discord metrics'
								: 'Legacy metrics (tap Retry to normalize)'
							: 'Not available'

			const actions = [
				<AlertActionButton
					key="retry"
					text="Retry Download"
					variant="primary"
					onPress={() => {
						AlertActionCreators.dismissAlert(key)
						void handleRetrySingle(font)
					}}
				/>,
			]

			if (hasSaf) {
				actions.push(
					<AlertActionButton
						key="upload"
						text="Upload Custom Font"
						variant="secondary"
						onPress={() => {
							AlertActionCreators.dismissAlert(key)
							void handleUploadOverride(font)
						}}
					/>,
				)
			}

			if (font.hasOverride) {
				actions.push(
					<AlertActionButton
						key="remove"
						text="Remove Override"
						variant="destructive"
						onPress={() => {
							AlertActionCreators.dismissAlert(key)
							void handleRemoveOverride(font)
						}}
					/>,
				)
			}

			actions.push(
				<AlertActionButton
					key="close"
					text="Close"
					variant="secondary"
					onPress={() => AlertActionCreators.dismissAlert(key)}
				/>,
			)

			AlertActionCreators.openAlert(
				key,
				<AlertModal
					title={font.displayName}
					content={`File: ${font.fileName}\nSource: ${getSourceLabel(font.source)}\nSize: ${formatBytes(font.sizeBytes)} (Official: ${formatBytes(font.expectedBytes)})\nMetrics: ${metricsText}\nOfficial pack: ${font.hasOfficial ? 'Available' : 'Not found'}\nDownloaded cache: ${font.hasDownloaded ? 'Present' : 'Empty'}\nCustom override: ${font.hasOverride ? 'Active' : 'None'}`}
					actions={actions}
				/>,
			)
		},
		[
			AlertActionButton,
			AlertModal,
			handleRemoveOverride,
			handleRetrySingle,
			handleUploadOverride,
			hasSaf,
		],
	)

	if (Platform.OS !== 'android') {
		return (
			<Page>
				<ScrollView
					showsVerticalScrollIndicator={false}
					contentContainerStyle={{ paddingBottom: 24 }}
				>
					<Stack spacing={24}>
						<TableRowGroup title="Status">
							<TableRow
								label="Android Only"
								subLabel="Display Name Fonts patches Android Play Asset Delivery font resolution. iOS clients already bundle these fonts natively."
								icon={<TableRowAssetIcon name="CircleInformationIcon" />}
							/>
						</TableRowGroup>
					</Stack>
				</ScrollView>
			</Page>
		)
	}

	const fonts = status?.fonts ?? []
	const readyCount = fonts.filter(f => f.source !== 'missing').length
	const officialCount = fonts.filter(f => f.source === 'official').length
	const downloadedCount = fonts.filter(f => f.source === 'downloaded').length
	const overrideCount = fonts.filter(f => f.source === 'override').length
	const missingCount = fonts.filter(f => f.source === 'missing').length

	const statusTitle = loading
		? 'Checking font pack...'
		: status
			? `${readyCount}/${fonts.length} fonts ready`
			: 'Native bridge unavailable'

	const statusSubLabel = status
		? `Hook: ${status.hookActive ? 'Active' : 'Inactive'} | Pack v${status.fontPackVersion}`
		: 'Restart Discord after updating the plugin jar.'

	return (
		<Page>
			<ScrollView
				showsVerticalScrollIndicator={false}
				contentContainerStyle={{ paddingBottom: 32 }}
			>
				<Stack spacing={24}>
					<TableRowGroup title="Status">
						<TableRow
							label={statusTitle}
							subLabel={statusSubLabel}
							icon={
								<TableRowAssetIcon
									name={
										status?.hookActive
											? 'CircleCheckIcon'
											: 'CircleInformationIcon'
									}
								/>
							}
						/>
						{status ? (
							<>
								<TableRow
									label="Official Pack"
									subLabel={`${officialCount}/${fonts.length} fonts from Play Asset Delivery`}
									icon={<TableRowAssetIcon name="CircleCheckIcon" />}
								/>
								<TableRow
									label="Downloaded Cache"
									subLabel={`${downloadedCount}/${fonts.length} fonts normalized to Discord metrics`}
									icon={<TableRowAssetIcon name="DownloadIcon" />}
								/>
								<TableRow
									label="Custom Overrides"
									subLabel={`${overrideCount}/${fonts.length} user-uploaded fonts`}
									icon={<TableRowAssetIcon name="UploadIcon" />}
								/>
								{missingCount > 0 ? (
									<TableRow
										label="Missing Fonts"
										subLabel={`${missingCount}/${fonts.length} fonts unavailable`}
										icon={<TableRowAssetIcon name="WarningIcon" />}
									/>
								) : null}
							</>
						) : null}
						<TableRow
							label="Font Source Priority"
							subLabel="Custom Override → Official Pack → Normalized Download"
							icon={<TableRowAssetIcon name="TextIcon" />}
						/>
						{hasSaf ? null : (
							<TableRow
								label="Custom Uploads Unavailable"
								subLabel="Install or update Hieuxyz Lib (1.0.7+) to enable custom font uploads via SAF."
								icon={<TableRowAssetIcon name="WarningIcon" />}
							/>
						)}
					</TableRowGroup>

					<TableRowGroup title="Actions">
						<TableRow
							label="Refresh Status"
							subLabel="Re-check local asset packs, cache, and overrides"
							icon={<TableRowAssetIcon name="RefreshIcon" />}
							onPress={() => {
								void refresh()
							}}
						/>
						<TableRow
							label="Retry Missing Fonts"
							subLabel={
								busyAll
									? 'Downloading fonts...'
									: 'Download only missing or un-normalized fonts'
							}
							icon={<TableRowAssetIcon name="DownloadIcon" />}
							disabled={busyAll || Boolean(busyFont)}
							onPress={() => {
								void handleRetryAll(false)
							}}
						/>
						<TableRow
							label="Re-download All Fonts"
							subLabel="Refresh downloaded cache with metric normalization"
							icon={<TableRowAssetIcon name="RetryIcon" />}
							disabled={busyAll || Boolean(busyFont)}
							onPress={confirmRedownloadAll}
						/>
						<TableRow
							label="Reload Discord"
							subLabel="Apply updated fonts by clearing Android Typeface cache"
							icon={<TableRowAssetIcon name="ArrowAngleLeftUpIcon" />}
							onPress={reloadDiscordApp}
						/>
					</TableRowGroup>

					<TableRowGroup title={`Fonts (${fonts.length})`}>
						{fonts.map(font => {
							const isBusy = busyFont === font.fileName
							const metricsNote =
								font.source === 'downloaded' && !font.metricsNormalized
									? ' (needs normalize)'
									: ''
							const subLabel = isBusy
								? 'Working...'
								: `${getSourceLabel(font.source)}${metricsNote} | ${formatBytes(font.sizeBytes)}`
							return (
								<TableRow
									key={font.fileName}
									label={font.displayName}
									subLabel={subLabel}
									icon={<TableRowAssetIcon name={getSourceIcon(font.source)} />}
									arrow
									disabled={busyAll || isBusy}
									onPress={() => openFontModal(font)}
								/>
							)
						})}
					</TableRowGroup>
				</Stack>
			</ScrollView>
		</Page>
	)
}
