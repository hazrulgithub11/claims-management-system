export const MAX_DOCUMENT_SIZE_BYTES = 10 * 1024 * 1024
export const MAX_DOCUMENTS_PER_CLAIM = 20

export const DOCUMENT_ACCEPT_ATTR =
  '.pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png'

const ALLOWED_EXTENSIONS_BY_MIME: Record<string, readonly string[]> = {
  'application/pdf': ['pdf'],
  'image/jpeg': ['jpg', 'jpeg'],
  'image/png': ['png'],
}

const ALL_ALLOWED_EXTENSIONS = new Set(['pdf', 'jpg', 'jpeg', 'png'])

function extractExtension(fileName: string): string | null {
  const trimmed = fileName.trim()
  const dotIndex = trimmed.lastIndexOf('.')
  if (dotIndex <= 0 || dotIndex === trimmed.length - 1) {
    return null
  }
  return trimmed.slice(dotIndex + 1).toLowerCase()
}

export function validateDocumentFile(file: File): string | null {
  if (file.size <= 0) {
    return `"${file.name}" is empty.`
  }
  if (file.size > MAX_DOCUMENT_SIZE_BYTES) {
    return `"${file.name}" exceeds the 10 MB size limit.`
  }

  const ext = extractExtension(file.name)
  if (!ext || !ALL_ALLOWED_EXTENSIONS.has(ext)) {
    return `"${file.name}" is not a supported file type. Allowed types: PDF, JPEG, PNG.`
  }

  const normalizedMime = file.type.split(';')[0]?.trim().toLowerCase() ?? ''
  if (normalizedMime) {
    const allowedExts = ALLOWED_EXTENSIONS_BY_MIME[normalizedMime]
    if (!allowedExts || !allowedExts.includes(ext)) {
      return `"${file.name}" has an unsupported content type. Allowed types: PDF, JPEG, PNG.`
    }
  }

  return null
}

export function formatFileSize(bytes: number): string {
  if (bytes < 1024) {
    return `${bytes} B`
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`
  }
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`
}

export function formatDocumentMimeLabel(fileType: string): string {
  switch (fileType.toLowerCase()) {
    case 'application/pdf':
      return 'PDF'
    case 'image/jpeg':
      return 'JPEG'
    case 'image/png':
      return 'PNG'
    default:
      return fileType
  }
}
