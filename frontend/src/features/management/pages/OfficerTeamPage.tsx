import { PageHeader } from '@/components/PageHeader'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { TeamPerformanceView } from '@/features/management/components/TeamPerformanceView'
import { TeamWorkloadView } from '@/features/management/components/TeamWorkloadView'

export function OfficerTeamPage() {
  return (
    <div className="space-y-6">
      <PageHeader
        title="Team Workload & Performance"
        description="Read-only visibility into active caseload distribution and team processing turnaround."
      />

      <Tabs defaultValue="workload" className="space-y-4">
        <TabsList>
          <TabsTrigger value="workload">Workload</TabsTrigger>
          <TabsTrigger value="performance">Performance</TabsTrigger>
        </TabsList>

        <TabsContent value="workload">
          <TeamWorkloadView />
        </TabsContent>

        <TabsContent value="performance">
          <TeamPerformanceView />
        </TabsContent>
      </Tabs>
    </div>
  )
}
