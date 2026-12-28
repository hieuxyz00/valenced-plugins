import { callNativeSafe } from '../../../shared/native'
import type {
	FontsStatusResponse,
	RemoveOverrideResult,
	RetryAllResult,
	RetryFontResult,
	UploadOverrideResult,
} from './types'

export async function getFontsStatus(): Promise<FontsStatusResponse | null> {
	return callNativeSafe<FontsStatusResponse>(
		'hieuxyz.displayNameFonts.getStatus',
		[],
	)
}

export async function retryFont(
	fileName: string,
): Promise<RetryFontResult | null> {
	return callNativeSafe<RetryFontResult>('hieuxyz.displayNameFonts.retryFont', [
		fileName,
	])
}

export async function retryAllFonts(
	force = false,
): Promise<RetryAllResult | null> {
	return callNativeSafe<RetryAllResult>('hieuxyz.displayNameFonts.retryAll', [
		force,
	])
}

interface HieuxyzSafApi {
	pickBinaryViaSaf?: (
		mimeType?: string,
		extraMimeTypes?: string[],
	) => Promise<string | null>
}

interface HieuxyzGlobal {
	valenced?: {
		hieuxyz?: {
			saf?: HieuxyzSafApi
		}
	}
}

function getLibSaf(): HieuxyzSafApi | null {
	try {
		const saf = (globalThis as HieuxyzGlobal).valenced?.hieuxyz?.saf
		return typeof saf?.pickBinaryViaSaf === 'function' ? saf : null
	} catch {
		return null
	}
}

export function isLibSafAvailable(): boolean {
	return getLibSaf() !== null
}

const FONT_MIME_TYPES = [
	'font/ttf',
	'font/otf',
	'application/x-font-ttf',
	'application/x-font-opentype',
	'application/octet-stream',
]

export async function uploadFontOverride(
	fileName: string,
): Promise<UploadOverrideResult | null> {
	const saf = getLibSaf()
	if (!saf?.pickBinaryViaSaf) {
		return { ok: false, error: 'Hieuxyz Lib (1.0.7+) is required for uploads' }
	}
	const base64 = await saf.pickBinaryViaSaf('*/*', FONT_MIME_TYPES)
	if (!base64) {
		return { ok: false, cancelled: true }
	}
	return callNativeSafe<UploadOverrideResult>(
		'hieuxyz.displayNameFonts.saveOverrideBase64',
		[fileName, base64],
	)
}

export async function removeFontOverride(
	fileName: string,
): Promise<RemoveOverrideResult | null> {
	return callNativeSafe<RemoveOverrideResult>(
		'hieuxyz.displayNameFonts.removeOverride',
		[fileName],
	)
}
