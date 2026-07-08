import { ResponseBodyEditor, type ResponseBodyEditorProps } from './ResponseBodyEditor'

export type TemplateBodyEditorProps = Omit<ResponseBodyEditorProps, 'language'>

export function TemplateBodyEditor(props: TemplateBodyEditorProps) {
  return <ResponseBodyEditor language="handlebars" {...props} />
}
