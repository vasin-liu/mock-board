import { Spin } from 'antd'
import { lazy, Suspense } from 'react'

const MonacoEditor = lazy(() => import('@monaco-editor/react'))

export type TemplateBodyEditorProps = {
  value?: string
  onChange?: (value: string) => void
  'aria-label'?: string
}

export function TemplateBodyEditor({
  value,
  onChange,
  'aria-label': ariaLabel = '模板响应体',
}: TemplateBodyEditorProps) {
  return (
    <Suspense fallback={<Spin tip="加载编辑器…" />}>
      <div data-testid="template-body-editor" aria-label={ariaLabel}>
        <MonacoEditor
          height="240px"
          language="handlebars"
          theme="vs"
          value={value ?? ''}
          onChange={(next) => onChange?.(next ?? '')}
          onMount={(editor) => {
            editor.updateOptions({ ariaLabel })
          }}
          options={{
            minimap: { enabled: false },
            wordWrap: 'on',
            scrollBeyondLastLine: false,
            fontSize: 13,
          }}
        />
      </div>
    </Suspense>
  )
}
