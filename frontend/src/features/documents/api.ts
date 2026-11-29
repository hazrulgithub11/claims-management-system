import { api } from '@/lib/api'
import type { ClaimDocument } from '@/features/documents/types'

export async function listDocuments(claimId: number): Promise<ClaimDocument[]> {
  const { data } = await api.get<ClaimDocument[]>(
    `/claims/${claimId}/documents`,
  )
  return data
}

export async function uploadDocument(
  claimId: number,
  file: File,
): Promise<ClaimDocument> {
  const formData = new FormData()
  formData.append('file', file)
  const { data } = await api.post<ClaimDocument>(
    `/claims/${claimId}/documents`,
    formData,
  )
  return data
}

export async function downloadDocument(
  claimId: number,
  documentId: number,
  fileName: string,
): Promise<void> {
  const response = await api.get<Blob>(
    `/claims/${claimId}/documents/${documentId}/content`,
    {
      responseType: 'blob',
    },
  )
  const blobUrl = URL.createObjectURL(response.data)
  try {
    const anchor = document.createElement('a')
    anchor.href = blobUrl
    anchor.download = fileName
    document.body.appendChild(anchor)
    anchor.click()
    anchor.remove()
  } finally {
    window.setTimeout(() => {
      URL.revokeObjectURL(blobUrl)
    }, 1000)
  }
}
