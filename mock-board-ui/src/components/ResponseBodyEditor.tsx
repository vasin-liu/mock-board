import { Spin } from 'antd'
import { lazy, Suspense } from 'react'

const MonacoEditor = lazy(() => import('@monaco-editor/react'))

export type ResponseBodyEditorLanguage = 'handlebars' | 'javascript'

export type ResponseBodyEditorProps = {
  language: ResponseBodyEditorLanguage
  value?: string
  onChange?: (value: string) => void
  'aria-label'?: string
  'data-testid'?: string
}

const EDITOR_DEFAULTS: Record<
  ResponseBodyEditorLanguage,
  { testId: string; ariaLabel: string }
> = {
  handlebars: { testId: 'template-body-editor', ariaLabel: '模板响应体' },
  javascript: { testId: 'script-body-editor', ariaLabel: '脚本响应体' },
}

export function ResponseBodyEditor({
  language,
  value,
  onChange,
  'aria-label': ariaLabelProp,
  'data-testid': testIdProp,
}: ResponseBodyEditorProps) {
  const defaults = EDITOR_DEFAULTS[language]
  const ariaLabel = ariaLabelProp ?? defaults.ariaLabel
  const testId = testIdProp ?? defaults.testId

  return (
    <Suspense
      fallback={
        <Spin tip="加载编辑器…" aria-busy="true" />
      }
    >
      <div
        data-testid={testId}
        aria-label={ariaLabel}
        role="textbox"
        aria-multiline="true"
        style={{ minHeight: 240, height: 240, width: '100%' }}
      >
        <MonacoEditor
          height="240px"
          language={language}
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
