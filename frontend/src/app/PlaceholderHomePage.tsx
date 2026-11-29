import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'

export function PlaceholderHomePage() {
  return (
    <main className="min-h-screen bg-muted/40 flex items-center justify-center p-6">
      <Card className="w-full max-w-md">
        <CardHeader>
          <CardTitle>Claims Management Platform</CardTitle>
          <CardDescription>
            Motor and property claims processing workspace.
          </CardDescription>
        </CardHeader>
        <CardContent className="text-sm text-muted-foreground">
          Application foundation initialized. Authentication and role views will
          be wired in Phase 3.
        </CardContent>
      </Card>
    </main>
  )
}
