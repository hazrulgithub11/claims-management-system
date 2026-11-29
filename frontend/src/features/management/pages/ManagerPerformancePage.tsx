import { PageHeader } from '@/components/PageHeader'
import { TeamPerformanceView } from '@/features/management/components/TeamPerformanceView'

export function ManagerPerformancePage() {
  return (
    <div className="space-y-6">
      <PageHeader
        title="Team Performance"
        description="Decision volumes, settlements, releases, and average processing turnaround across staff."
      />
      <TeamPerformanceView />
    </div>
  )
}
