export type FontSource = 'override' | 'official' | 'downloaded' | 'missing'

export interface FontStatus {
	fileName: string
	displayName: string
	source: FontSource
	sizeBytes: number
	expectedBytes: number
	metricsNormalized: boolean
	hasOfficial: boolean
	hasOverride: boolean
	hasDownloaded: boolean
	url: string
}

export interface FontsStatusResponse {
	fonts: FontStatus[]
	fontPackVersion: string
	fontsReadyFieldFound: boolean
	hookActive: boolean
}

export interface RetryFontResult {
	ok: boolean
	error?: string | null
	font?: FontStatus
}

export interface RetryAllResult {
	ok: boolean
	count: number
	total: number
	failed: number
	fonts?: FontStatus[]
}

export interface UploadOverrideResult {
	ok: boolean
	cancelled?: boolean
	error?: string | null
	font?: FontStatus
}

export interface RemoveOverrideResult {
	ok: boolean
	font?: FontStatus
}
