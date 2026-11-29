import { Link } from 'react-router'
import { FileText } from 'lucide-react'
import { PageHeader } from '@/components/PageHeader'
import { buttonVariants } from '@/components/ui/button'
import { TeamWorkloadView } from '@/features/management/components/TeamWorkloadView'

export function ManagerWorkloadPage() {
  return (
    <div className="space-y-6">
      <PageHeader
        title="Officer Workload"
        description="Real-time active caseload distribution across all active claims officers and the unassigned queue."
        actions={
          <Link
            to="/manager/claims"
            className={buttonVariants({ variant: 'outline', size: 'sm' })}
          >
            <FileText className="size-4" />
            All Claims
          </Link>
        }
      />
      <TeamWorkloadView />
    </div>
  )
}
