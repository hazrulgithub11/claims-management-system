import { Construction } from 'lucide-react'
import { PageHeader } from '@/components/PageHeader'
import { Card, CardContent } from '@/components/ui/card'

interface ComingSoonPageProps {
  title: string
  description: string
}

export function ComingSoonPage({ title, description }: ComingSoonPageProps) {
  return (
    <div className="space-y-6">
      <PageHeader title={title} description={description} />
      <Card>
        <CardContent className="flex flex-col items-center justify-center py-12 text-center">
          <div className="flex size-10 items-center justify-center rounded-full border bg-muted/40 text-muted-foreground">
            <Construction className="size-5" />
          </div>
          <p className="mt-3 text-sm font-medium text-foreground">
            View scheduled for upcoming implementation
          </p>
          <p className="mt-1 max-w-sm text-xs text-muted-foreground">
            The navigation and role protection for this route are active.
          </p>
        </CardContent>
      </Card>
    </div>
  )
}
