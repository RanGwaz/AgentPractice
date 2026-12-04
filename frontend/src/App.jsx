import { useEffect, useRef, useState } from 'react'

const workflowSteps = [
  { title: '点位设计' },
  { title: '日志预览' },
  { title: '确认入库' },
  { title: '指标结果' },
]

function readPartialJsonString(source, key) {
  const keyPosition = source.indexOf(`"${key}"`)
  if (keyPosition < 0) return ''
  const colonPosition = source.indexOf(':', keyPosition + key.length + 2)
  if (colonPosition < 0) return ''
  let valuePosition = colonPosition + 1
  while (/\s/.test(source[valuePosition] || '')) valuePosition += 1
  if (source[valuePosition] !== '"') return ''
  let escaped = false
  let rawValue = ''
  for (let index = valuePosition + 1; index < source.length; index += 1) {
    const character = source[index]
    if (escaped) {
      rawValue += character
      escaped = false
    } else if (character === '\\') {
      rawValue += character
      escaped = true
    } else if (character === '"') {
      return decodePartialJsonString(rawValue)
    } else {
      rawValue += character
    }
  }
  return decodePartialJsonString(escaped ? rawValue.slice(0, -1) : rawValue)
}

function decodePartialJsonString(value) {
  try {
    return JSON.parse(`"${value}"`)
  } catch {
    return value.replace(/\\n/g, '\n').replace(/\\r/g, '\r').replace(/\\t/g, '\t').replace(/\\"/g, '"').replace(/\\\\/g, '\\')
  }
}

function extractPartialDesign(source) {
  if (!source) return null
  return Object.fromEntries([
    'eventCode', 'eventName', 'businessPurpose', 'triggerCondition', 'triggerTiming',
    'reportingFrequency', 'reportingChannel', 'eventParameters', 'privacyRequirements', 'relatedMetrics',
  ].map((key) => [key, readPartialJsonString(source, key)]))
}

function normalizeDatabaseType(type, meaning) {
  const value = `${type || ''} ${meaning || ''}`.toLowerCase()
  if (/timestamp|datetime|日期|时间/.test(value)) return 'TIMESTAMP'
  if (/boolean|bool|布尔/.test(value)) return 'BOOLEAN'
  if (/integer|int|long|整数|次数|计数/.test(value)) return 'INTEGER'
  if (/decimal|double|float|number|numeric|数字|数值|小数|电量|金额|时长/.test(value)) return 'DECIMAL'
  if (/json|对象|数组/.test(value)) return 'JSON'
  return 'VARCHAR'
}

function parseEventFields(value, isStreaming) {
  if (!value) return []
  return value.split(/\r?\n|[；;]+/).map((line) => line.trim()).filter(Boolean).map((line) => {
    const columns = line.split(/\s*[|｜]\s*/).map((column) => column.trim())
    if (columns.length >= 4 && (!isStreaming || columns.length >= 5)) {
      return {
        name: columns[0].replace(/^[\s•*-]+/, ''),
        type: normalizeDatabaseType(columns[1], columns[3]),
        required: columns[2] || '待确认',
        meaning: columns[3] || '待确认',
        privacy: columns[4] || '—',
      }
    }
    if (isStreaming) return null
    const match = line.match(/^([^（(：:]+)\s*(?:[（(]([^）)]+)[）)])?\s*[:：]?\s*(.*)$/)
    if (!match) return { name: line, type: 'VARCHAR', required: '待确认', meaning: '待确认', privacy: '—' }
    const details = (match[2] || match[3] || '').split(/[，,]/).map((part) => part.trim()).filter(Boolean)
    const type = details[0] || ''
    const required = details.find((part) => /必填|选填|required|optional/i.test(part)) || '待确认'
    const meaning = details.filter((part) => part !== type && part !== required).join('，') || match[3] || '待确认'
    const privacy = /敏感|脱敏|加密|隐私/.test(meaning) ? meaning : '—'
    return { name: match[1].trim(), type: normalizeDatabaseType(type, meaning), required, meaning, privacy }
  }).filter(Boolean)
}

function formatElapsed(milliseconds) {
  if (milliseconds == null) return ''
  const seconds = Math.max(1, Math.round(milliseconds / 1000))
  if (seconds < 60) return `${seconds} 秒`
  const minutes = Math.floor(seconds / 60)
  const remainingSeconds = seconds % 60
  return remainingSeconds ? `${minutes} 分 ${remainingSeconds} 秒` : `${minutes} 分钟`
}

async function streamLogValue(value, onUpdate) {
  const text = String(value ?? '')
  const characters = Array.from(text)
  const animatedCharacters = characters.slice(0, 120)
  let current = ''
  for (const character of animatedCharacters) {
    current += character
    onUpdate(current)
    await new Promise((resolve) => window.setTimeout(resolve, 8))
  }
  if (characters.length > animatedCharacters.length) {
    current += characters.slice(animatedCharacters.length).join('')
    onUpdate(current)
  }
  return value
}

function parseSseFrame(frame) {
  let eventName = 'message'
  const dataLines = []
  frame.split('\n').forEach((line) => {
    if (line.startsWith('event:')) eventName = line.slice(6).trim()
    if (line.startsWith('data:')) dataLines.push(line.slice(5).replace(/^ /, ''))
  })
  return { eventName, data: dataLines.join('\n') }
}

function escapeMarkdownCell(value) {
  return String(value || '').replace(/\|/g, '\\|').replace(/\r?\n/g, ' ')
}

function sampleValueForType(type) {
  if (type === 'INTEGER' || type === 'DECIMAL') return 0
  if (type === 'BOOLEAN') return false
  if (type === 'JSON') return {}
  if (type === 'TIMESTAMP') return 'ISO-8601'
  return '<VARCHAR>'
}

function formatDesignMarkdown(design, isStreaming) {
  const fields = parseEventFields(design.eventParameters, isStreaming)
  const sections = []
  if (design.eventName) sections.push(`# ${design.eventName}`)
  if (design.eventCode) sections.push(`事件编码：\`${design.eventCode}\``)
  if (design.businessPurpose) sections.push(`## 业务目的\n${design.businessPurpose}`)
  const reportingRows = [
    ['触发条件', design.triggerCondition],
    ['触发时机', design.triggerTiming],
    ['上报频率', design.reportingFrequency],
    ['上报渠道', design.reportingChannel],
  ].filter((row) => row[1])
  if (reportingRows.length) sections.push(`## 触发与上报\n| 项目 | 设计说明 |\n| --- | --- |\n${reportingRows.map((row) => `| ${row[0]} | ${escapeMarkdownCell(row[1])} |`).join('\n')}`)
  if (fields.length) {
    const fieldRows = fields.map((field) => `| \`${escapeMarkdownCell(field.name)}\` | \`${field.type}\` | ${escapeMarkdownCell(field.required)} | ${escapeMarkdownCell(field.meaning)} | ${escapeMarkdownCell(field.privacy)} |`).join('\n')
    sections.push(`## 事件字段\n| 字段名 | 数据库类型 | 必填 | 字段含义 | 隐私处理 |\n| --- | --- | --- | --- | --- |\n${fieldRows}`)
    const properties = Object.fromEntries(fields.map((field) => [field.name, sampleValueForType(field.type)]))
    const sampleLog = { eventName: design.eventCode || '<event_code>', eventTime: 'ISO-8601', properties }
    sections.push(`## 日志结构示例\n\`\`\`json\n${JSON.stringify(sampleLog, null, 2)}\n\`\`\``)
  }
  if (design.privacyRequirements) sections.push(`## 隐私处理\n${design.privacyRequirements}`)
  if (design.relatedMetrics) sections.push(`## 关联指标\n${design.relatedMetrics}`)
  return sections.join('\n\n')
}

function renderInlineMarkdown(text, key) {
  return String(text).split(/(`[^`]+`|\*\*[^*]+\*\*)/g).map((part, index) => {
    if (part.startsWith('`') && part.endsWith('`')) return <code key={`${key}-${index}`}>{part.slice(1, -1)}</code>
    if (part.startsWith('**') && part.endsWith('**')) return <strong key={`${key}-${index}`}>{part.slice(2, -2)}</strong>
    return part
  })
}

function splitMarkdownTableRow(line) {
  return line.trim().replace(/^\|/, '').replace(/\|$/, '').split(/(?<!\\)\|/).map((cell) => cell.replace(/\\\|/g, '|').trim())
}

function MarkdownOutput({ markdown, isStreaming }) {
  const lines = markdown.split('\n')
  const blocks = []
  let index = 0
  while (index < lines.length) {
    const line = lines[index].trim()
    if (!line) {
      index += 1
      continue
    }
    if (line.startsWith('```')) {
      const language = line.slice(3).trim()
      const codeLines = []
      index += 1
      while (index < lines.length && !lines[index].trim().startsWith('```')) codeLines.push(lines[index++])
      index += 1
      blocks.push(<pre className="markdown-code" key={`code-${index}`}><code data-language={language}>{codeLines.join('\n')}</code></pre>)
      continue
    }
    const heading = line.match(/^(#{1,3})\s+(.+)$/)
    if (heading) {
      const Heading = `h${heading[1].length}`
      blocks.push(<Heading key={`heading-${index}`}>{renderInlineMarkdown(heading[2], `heading-${index}`)}</Heading>)
      index += 1
      continue
    }
    if (line.startsWith('|') && index + 1 < lines.length && /^\|?\s*:?-{3,}/.test(lines[index + 1].trim())) {
      const headers = splitMarkdownTableRow(line)
      index += 2
      const rows = []
      while (index < lines.length && lines[index].trim().startsWith('|')) rows.push(splitMarkdownTableRow(lines[index++]))
      blocks.push(<div className="markdown-table-scroller" key={`table-${index}`}><table className="markdown-table"><thead><tr>{headers.map((cell, cellIndex) => <th key={cellIndex}>{renderInlineMarkdown(cell, `th-${index}-${cellIndex}`)}</th>)}</tr></thead><tbody>{rows.map((row, rowIndex) => <tr key={rowIndex}>{headers.map((header, cellIndex) => <td key={cellIndex}>{renderInlineMarkdown(row[cellIndex] || '', `td-${index}-${rowIndex}-${cellIndex}`)}</td>)}</tr>)}</tbody></table></div>)
      continue
    }
    if (/^[-*]\s+/.test(line)) {
      const items = []
      while (index < lines.length && /^\s*[-*]\s+/.test(lines[index])) items.push(lines[index++].replace(/^\s*[-*]\s+/, ''))
      blocks.push(<ul key={`list-${index}`}>{items.map((item, itemIndex) => <li key={itemIndex}>{renderInlineMarkdown(item, `li-${index}-${itemIndex}`)}</li>)}</ul>)
      continue
    }
    const paragraph = [line]
    index += 1
    while (index < lines.length && lines[index].trim() && !/^(#{1,3}\s|```|\|)/.test(lines[index].trim())) paragraph.push(lines[index++].trim())
    blocks.push(<p key={`paragraph-${index}`}>{renderInlineMarkdown(paragraph.join(' '), `paragraph-${index}`)}</p>)
  }
  return <div className={`markdown-output ${isStreaming ? 'is-streaming' : ''}`}>{blocks}{isStreaming && markdown && <span className="typing-cursor" aria-hidden="true" />}</div>
}

function DesignDocument({ design, streamText, isStreaming, completedAt, elapsedMilliseconds, onRegenerate, canRegenerate, onContinue }) {
  const [copied, setCopied] = useState(false)
  const contentRef = useRef(null)
  const currentDesign = design || extractPartialDesign(streamText) || {}
  const markdown = formatDesignMarkdown(currentDesign, isStreaming)
  useEffect(() => {
    if (isStreaming && contentRef.current) contentRef.current.scrollTo({ top: contentRef.current.scrollHeight, behavior: 'smooth' })
  }, [markdown, isStreaming])
  async function copyMarkdown() {
    if (!markdown || !navigator.clipboard) return
    try {
      await navigator.clipboard.writeText(markdown)
      setCopied(true)
      window.setTimeout(() => setCopied(false), 1600)
    } catch {
      setCopied(false)
    }
  }
  const status = isStreaming ? '生成中' : design?.complete ? '已完成' : design ? '待补充' : '待生成'
  return <section className="design-document">
    <header className="output-toolbar">
      <div className="output-title"><h2>AI 埋点方案生成区</h2><span className={`output-status ${isStreaming ? 'is-generating' : design ? 'is-complete' : ''}`}>{status}</span></div>
      <div className="output-actions">
        <button type="button" disabled={!markdown} onClick={copyMarkdown}>{copied ? '已复制' : '复制 Markdown'}</button>
        <button type="button" disabled={!canRegenerate || isStreaming} onClick={onRegenerate}>重新生成</button>
      </div>
    </header>
    <div className="output-content" ref={contentRef} aria-live="polite">
      {markdown ? <MarkdownOutput markdown={markdown} isStreaming={isStreaming} /> : isStreaming ? <div className="output-starting"><span className="typing-cursor" /></div> : <div className="output-empty"><span className="empty-sparkle">✦</span><p>填写左侧场景与需求，生成埋点方案。</p></div>}
    </div>
    <footer className="output-footer">
      <div className="output-footer-copy">
        <span>生成报文仅用于当前预览，确认入库后将落库归档。</span>
        {completedAt && <small>完成于 {new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'medium' }).format(completedAt)} · 处理时长 {formatElapsed(elapsedMilliseconds)}</small>}
      </div>
      {design?.complete && <button className="primary-button" type="button" onClick={onContinue}>确认方案，进入第 2 步：日志预览 →</button>}
    </footer>
  </section>
}

function getLogFieldType(value) {
  if (typeof value === 'number') return '#'
  if (typeof value === 'boolean') return 'b'
  if (value && typeof value === 'object') return Array.isArray(value) ? '[]' : '{}'
  return 't'
}

function formatLogTimestamp(value, timestampFormat) {
  if (!value || timestampFormat === 'iso') return value || ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false }).format(date)
}

function renderJsonWithHighlight(jsonText) {
  const tokenPattern = /("(?:\\.|[^"\\])*"(?=\s*:))|("(?:\\.|[^"\\])*")|(-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)|\b(true|false|null)\b/g
  const tokens = []
  let lastIndex = 0
  let match
  while ((match = tokenPattern.exec(jsonText)) !== null) {
    if (match.index > lastIndex) tokens.push(jsonText.slice(lastIndex, match.index))
    const tokenClass = match[1] ? 'json-token-key' : match[2] ? 'json-token-string' : match[3] ? 'json-token-number' : 'json-token-literal'
    tokens.push(<span className={tokenClass} key={`${match.index}-${tokenClass}`}>{match[0]}</span>)
    lastIndex = tokenPattern.lastIndex
  }
  if (lastIndex < jsonText.length) tokens.push(jsonText.slice(lastIndex))
  return tokens
}

function copyText(value) {
  if (!navigator.clipboard) return Promise.resolve(false)
  return navigator.clipboard.writeText(String(value ?? '')).then(() => true).catch(() => false)
}

function ExpandedLogDetail({ log, timestampFormat, tab, onTabChange }) {
  const fields = [
    ['logId', log.logId],
    ['eventName', log.eventName],
    ['eventTime', formatLogTimestamp(log.eventTime, timestampFormat)],
    ...Object.entries(log.properties || {}),
  ]
  const jsonText = JSON.stringify(log, null, 2)
  return <div className="log-detail-panel">
    <div className="log-detail-tabs" role="tablist" aria-label="日志详情视图">
      <button className={tab === 'table' ? 'active' : ''} onClick={() => onTabChange('table')} role="tab" aria-selected={tab === 'table'} type="button">Table</button>
      <button className={tab === 'json' ? 'active' : ''} onClick={() => onTabChange('json')} role="tab" aria-selected={tab === 'json'} type="button">JSON</button>
    </div>
    {tab === 'table' ? <div className="log-fields-scroll"><table className="log-fields-table"><thead><tr><th>类型</th><th>字段名</th><th>字段值</th></tr></thead><tbody>
      {fields.map(([name, value]) => <tr key={name}><td><span className={`log-type-icon ${getLogFieldType(value) === '#' ? 'is-number' : ''}`}>{getLogFieldType(value)}</span></td><td className="log-field-name">{name}</td><td><div className="log-field-value"><span>{typeof value === 'object' && value !== null ? JSON.stringify(value) : String(value ?? '')}</span><button className="field-copy-button" aria-label={`复制字段 ${name}`} onClick={() => copyText(typeof value === 'object' && value !== null ? JSON.stringify(value) : value)} type="button">⧉</button></div></td></tr>)}
    </tbody></table></div> : <pre className="log-json-detail"><code>{renderJsonWithHighlight(jsonText)}</code></pre>}
  </div>
}

function TranslationOutput({ result, logs, isAnimating, onPrevious, onContinue }) {
  const [timestampFormat, setTimestampFormat] = useState('iso')
  const [expandedRows, setExpandedRows] = useState(new Set())
  const [detailTabs, setDetailTabs] = useState({})
  const [copied, setCopied] = useState(false)
  const contentRef = useRef(null)
  const sourceLogs = result?.eventLogs || []
  const hitCount = sourceLogs.length
  const allExpanded = logs.length > 0 && logs.every((log, index) => expandedRows.has(log.logId || String(index)))
  const canContinue = Boolean(result && hitCount > 0 && logs.length >= hitCount && !isAnimating)
  useEffect(() => {
    setExpandedRows(new Set())
    setDetailTabs({})
    setTimestampFormat('iso')
  }, [result])
  useEffect(() => {
    if (isAnimating && contentRef.current) contentRef.current.scrollTo({ top: contentRef.current.scrollHeight, behavior: 'smooth' })
  }, [logs, isAnimating])
  async function copyAllLogs() {
    if (!result) return
    setCopied(await copyText(JSON.stringify(result.eventLogs || [], null, 2)))
    window.setTimeout(() => setCopied(false), 1600)
  }
  function toggleAllRows() {
    if (allExpanded) {
      setExpandedRows(new Set())
      return
    }
    setExpandedRows(new Set(logs.map((log, index) => log.logId || String(index))))
  }
  function toggleRow(key) {
    setExpandedRows((current) => {
      const next = new Set(current)
      if (next.has(key)) next.delete(key)
      else next.add(key)
      return next
    })
  }
  function setRowTab(key, tab) {
    setDetailTabs((current) => ({ ...current, [key]: tab }))
  }
  return <section className="work-pane output-pane">
    <header className="pane-toolbar log-stream-toolbar">
      <div className="pane-heading"><h2>AI 模拟日志输出区</h2><span className={`log-hit-badge ${isAnimating ? 'is-streaming' : ''}`}>{isAnimating && <i aria-hidden="true" />}{isAnimating ? `生成中 · 共 ${hitCount} 条` : result ? `共命中 ${hitCount} 条日志` : '待生成'}</span></div>
      <div className="log-stream-tools">
        <button className="log-tool-button" disabled={!result || isAnimating || logs.length === 0} onClick={toggleAllRows} type="button">{allExpanded ? '全部折叠' : '全部展开'}</button>
        <button className={`log-time-toggle ${timestampFormat === 'formatted' ? 'is-on' : ''}`} disabled={logs.length === 0} onClick={() => setTimestampFormat((current) => current === 'iso' ? 'formatted' : 'iso')} type="button"><span>时间戳</span><strong>{timestampFormat === 'iso' ? '原始 ISO' : '格式化'}</strong><i aria-hidden="true" /></button>
        <button className="log-tool-button" disabled={!result || isAnimating} onClick={copyAllLogs} type="button">{copied ? '已复制' : '复制全部 JSON'}</button>
      </div>
    </header>
    <div className="pane-scroll log-stream-scroll" ref={contentRef} aria-live="polite">
      {logs.length > 0 ? <div className="log-stream-list">{logs.map((log, index) => {
        const rowKey = log.logId || String(index)
        const expanded = expandedRows.has(rowKey)
        const summaryFields = [['eventName', log.eventName], ...Object.entries(log.properties || {})].filter(([, value]) => value !== '' && value != null)
        return <article className={`log-stream-row ${expanded ? 'is-expanded' : ''} ${isAnimating ? 'is-writing' : ''}`} key={rowKey}>
          <div className="log-stream-summary">
            <button className="log-expand-button" aria-label={expanded ? '折叠日志' : '展开日志'} aria-expanded={expanded} disabled={isAnimating} onClick={() => toggleRow(rowKey)} type="button"><span>{expanded ? '▼' : '▶'}</span></button>
            <span className="log-stream-index">{index + 1}</span>
            <time className="log-stream-time">{formatLogTimestamp(log.eventTime, timestampFormat)}</time>
            <div className="log-inline-fields">{summaryFields.map(([name, value]) => <span className="log-inline-pair" key={name}><span className="log-inline-key">{name}</span><span className="log-inline-value">{typeof value === 'object' ? JSON.stringify(value) : String(value)}</span></span>)}{isAnimating && index === logs.length - 1 && <i className="log-stream-caret" aria-hidden="true" />}</div>
            <button className="log-copy-button" aria-label="复制单条 JSON" disabled={isAnimating} onClick={() => copyText(JSON.stringify(log, null, 2))} type="button">⧉</button>
          </div>
          {expanded && <ExpandedLogDetail log={log} timestampFormat={timestampFormat} tab={detailTabs[rowKey] || 'table'} onTabChange={(tab) => setRowTab(rowKey, tab)} />}
        </article>
      })}</div> : isAnimating ? <div className="pane-empty"><span className="typing-cursor" /></div> : <div className="pane-empty"><span className="empty-sparkle">⌕</span><p>生成的事件日志会显示在这里。</p></div>}
    </div>
    <footer className="pane-footer">
      <div className="pane-footer-note">日志预览仅用于确认；继续后将校验、脱敏并入库。</div>
      <div className="pane-footer-actions"><button className="secondary-button" disabled={isAnimating} onClick={onPrevious} type="button">上一步</button><button className="primary-button" disabled={!canContinue} onClick={onContinue} type="button">下一步：确认入库 →</button></div>
    </footer>
  </section>
}

function IngestionSummary({ result }) {
  if (!result) return null
  const counts = [
    { label: '已接收', value: result.receivedCount },
    { label: '已入库', value: result.storedCount },
    { label: '重复忽略', value: result.duplicateCount },
    { label: '未通过', value: result.rejectedCount },
  ]
  return <section className="preview-section">
    <div className="preview-heading">
      <div>
        <span className="eyebrow">入库结果</span>
        <h3>{result.storedCount} 条日志已保存</h3>
      </div>
    </div>
    <div className="count-grid">
      {counts.map((item) => <div className="count-card" key={item.label}>
        <span>{item.label}</span>
        <strong>{item.value}</strong>
      </div>)}
    </div>
    {result.results?.length > 0 && <ul className="status-list">
      {result.results.map((item) => <li key={`${item.logId}-${item.state}`}>
        <span className={item.state === '已入库' ? 'status-dot success' : 'status-dot'} />
        <span>{item.logId}</span>
        <strong>{item.state}</strong>
      </li>)}
    </ul>}
  </section>
}

function MetricResults({ result }) {
  if (!result) return null
  return <section className="preview-section">
    <div className="preview-heading">
      <div>
        <span className="eyebrow">计算完成</span>
        <h3>{result.metricCount} 项指标</h3>
      </div>
    </div>
    <div className="metric-grid">
      {result.results?.map((item) => <article className={`metric-card ${item.state === '成功' ? 'is-success' : ''}`} key={`${item.metricName}-${item.operation}`}>
        <span className="metric-state">{item.state}</span>
        <h4>{item.metricName}</h4>
        <strong className="metric-value">{item.value}</strong>
        <span className="metric-detail">匹配 {item.matchedEventCount} 条事件 · {item.operation}</span>
      </article>)}
    </div>
  </section>
}

export default function App() {
  const [activeStep, setActiveStep] = useState(0)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [sceneDescription, setSceneDescription] = useState('')
  const [metricRequirements, setMetricRequirements] = useState('')
  const [dataDictionary, setDataDictionary] = useState('')
  const [eventScript, setEventScript] = useState('')
  const [designResult, setDesignResult] = useState(null)
  const [designDraftText, setDesignDraftText] = useState('')
  const [designCompletedAt, setDesignCompletedAt] = useState(null)
  const [designElapsedMilliseconds, setDesignElapsedMilliseconds] = useState(null)
  const [translationResult, setTranslationResult] = useState(null)
  const [streamedLogs, setStreamedLogs] = useState([])
  const [ingestionResult, setIngestionResult] = useState(null)
  const [metricResult, setMetricResult] = useState(null)
  const designFormRef = useRef(null)

  async function request(path, body, keepBusy = false) {
    setBusy(true)
    setError('')
    try {
      const response = await fetch(`/api/v1/tracking/${path}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      })
      const result = await response.json().catch(() => ({}))
      if (!response.ok) throw new Error(result.message || `请求失败（${response.status}）`)
      return result
    } catch (requestError) {
      setError(requestError.message || '请求失败，请确认服务已启动。')
      return null
    } finally {
      if (!keepBusy) setBusy(false)
    }
  }

  async function submitDesign(event) {
    event.preventDefault()
    const startedAt = performance.now()
    let receivedText = ''
    let finalDesign = null
    setBusy(true)
    setError('')
    setDesignResult(null)
    setDesignDraftText('')
    setDesignCompletedAt(null)
    setDesignElapsedMilliseconds(null)
    try {
      const response = await fetch('/api/v1/tracking/design/stream', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ sceneDescription, metricRequirements, dataDictionary }),
      })
      if (!response.ok) {
        const result = await response.json().catch(() => ({}))
        throw new Error(result.message || `请求失败（${response.status}）`)
      }
      if (!response.body) throw new Error('浏览器不支持流式响应。')
      const reader = response.body.getReader()
      const decoder = new TextDecoder()
      let pending = ''
      let streamError = ''
      function consumeFrame(frame) {
        if (!frame.trim()) return
        const message = parseSseFrame(frame)
        if (message.eventName === 'token') {
          receivedText += message.data
          setDesignDraftText(receivedText)
        } else if (message.eventName === 'complete') {
          finalDesign = JSON.parse(message.data)
          setDesignResult(finalDesign)
          setDesignCompletedAt(new Date())
          setDesignElapsedMilliseconds(performance.now() - startedAt)
          setTranslationResult(null)
          setStreamedLogs([])
          setIngestionResult(null)
          setMetricResult(null)
        } else if (message.eventName === 'error') {
          streamError = message.data || '点位设计生成失败。'
        }
      }
      while (true) {
        const { value, done } = await reader.read()
        pending += decoder.decode(value || new Uint8Array(), { stream: !done }).replace(/\r\n/g, '\n')
        let frameEnd = pending.indexOf('\n\n')
        while (frameEnd >= 0) {
          consumeFrame(pending.slice(0, frameEnd))
          pending = pending.slice(frameEnd + 2)
          frameEnd = pending.indexOf('\n\n')
        }
        if (done) {
          if (pending.trim()) consumeFrame(pending)
          break
        }
      }
      if (streamError) throw new Error(streamError)
      if (!finalDesign) throw new Error('模型流已结束，但没有收到完整设计。')
    } catch (requestError) {
      setError(requestError.message || '请求失败，请确认服务已启动。')
    } finally {
      setBusy(false)
    }
  }

  function regenerateDesign() {
    designFormRef.current?.requestSubmit()
  }

  async function submitTranslation(event) {
    event.preventDefault()
    setTranslationResult(null)
    setStreamedLogs([])
    const result = await request('translate', { eventScript, eventDesign: designResult.eventDesign }, true)
    if (!result) {
      setBusy(false)
      return
    }
    setTranslationResult(result)
    setIngestionResult(null)
    setMetricResult(null)
    const logs = result.eventLogs || []
    const displayLogs = []
    function publishLogs() {
      setStreamedLogs(displayLogs.map((log) => ({ ...log, properties: { ...log.properties } })))
    }
    for (const sourceLog of logs) {
      const displayLog = { logId: sourceLog.logId, eventName: '', eventTime: '', properties: {} }
      displayLogs.push(displayLog)
      publishLogs()
      displayLog.eventTime = await streamLogValue(sourceLog.eventTime, (partial) => {
        displayLog.eventTime = partial
        publishLogs()
      })
      publishLogs()
      displayLog.eventName = await streamLogValue(sourceLog.eventName, (partial) => {
        displayLog.eventName = partial
        publishLogs()
      })
      publishLogs()
      for (const [name, value] of Object.entries(sourceLog.properties || {})) {
        displayLog.properties[name] = ''
        await streamLogValue(value, (partial) => {
          displayLog.properties[name] = partial
          publishLogs()
        })
        displayLog.properties[name] = value
        publishLogs()
      }
    }
    setBusy(false)
  }

  async function submitIngestion() {
    const eventLogs = translationResult?.eventLogs || []
    const result = await request('logs', { eventLogs })
    if (!result) return
    setIngestionResult(result)
    setMetricResult(null)
  }

  async function submitMetrics(event) {
    event.preventDefault()
    const eventDesign = designResult.eventDesign
    const availableFields = [...new Set((translationResult?.eventLogs || []).flatMap((log) => Object.keys(log.properties || {})))]
    const result = await request('metrics', {
      metricRequirements,
      eventCode: eventDesign.eventCode,
      availableFields,
      logIds: (translationResult?.eventLogs || []).map((log) => log.logId),
    })
    if (result) setMetricResult(result)
  }

  function resetWorkflow() {
    setActiveStep(0)
    setError('')
    setSceneDescription('')
    setMetricRequirements('')
    setDataDictionary('')
    setEventScript('')
    setDesignResult(null)
    setDesignDraftText('')
    setDesignCompletedAt(null)
    setDesignElapsedMilliseconds(null)
    setTranslationResult(null)
    setStreamedLogs([])
    setIngestionResult(null)
    setMetricResult(null)
  }

  function editDesignInput(setter, value) {
    setter(value)
    setActiveStep(0)
    setDesignResult(null)
    setDesignDraftText('')
    setDesignCompletedAt(null)
    setDesignElapsedMilliseconds(null)
    setTranslationResult(null)
    setStreamedLogs([])
    setIngestionResult(null)
    setMetricResult(null)
  }

  function canOpenStep(index) {
    if (index === 0) return true
    if (index === 1) return Boolean(designResult?.complete)
    if (index === 2) return Boolean(translationResult?.eventLogs?.length)
    return Boolean(ingestionResult && ingestionResult.rejectedCount === 0)
  }

  return <div className="app-shell">
    <header className="topbar">
      <div className="topbar-inner">
        <a className="brand" href="#top">埋点设计工作台</a>
        <nav className="top-stepper" aria-label="埋点处理步骤">
          {workflowSteps.map((step, index) => <div className="top-step-slot" key={step.title}>
            <button className={`top-step-button ${activeStep === index ? 'active' : ''} ${index < activeStep ? 'complete' : ''}`} disabled={!canOpenStep(index) || busy} onClick={() => { setActiveStep(index); setError('') }} type="button">
              <span className="top-step-number">{index < activeStep ? '✓' : index + 1}</span><span>{step.title}</span>
            </button>
            {index < workflowSteps.length - 1 && <span className={`top-step-connector ${index < activeStep ? 'complete' : ''}`} />}
          </div>)}
        </nav>
        <button className="reset-button" disabled={busy} onClick={resetWorkflow} type="button">新建流程</button>
      </div>
    </header>
    <main className="workspace" id="top">
      <section className="workbench">
        {activeStep === 0 && <div className="design-workspace">
          <aside className="work-pane input-pane design-input-panel">
            <header className="pane-toolbar input-toolbar"><div className="pane-heading"><span className="pane-step">第 1 步</span><h2>点位设计</h2></div></header>
            <form ref={designFormRef} onSubmit={submitDesign}>
              <label>业务场景<textarea required value={sceneDescription} onChange={(event) => editDesignInput(setSceneDescription, event.target.value)} placeholder="说明业务动作、触发时间和需要采集的车辆或用户字段" /></label>
              <label>指标需求<textarea required value={metricRequirements} onChange={(event) => editDesignInput(setMetricRequirements, event.target.value)} placeholder="例如：完成次数、充入电量总和、平均时长" /></label>
              <label>数据字典 <span>可选</span><textarea value={dataDictionary} onChange={(event) => editDesignInput(setDataDictionary, event.target.value)} placeholder="字段名、类型、业务含义和单位" /></label>
              <div className="input-actions"><button className="primary-button" disabled={busy} type="submit">{busy ? '生成中…' : '生成设计文档'}</button></div>
            </form>
          </aside>
          <DesignDocument design={designResult?.eventDesign} streamText={designDraftText} isStreaming={busy} completedAt={designCompletedAt} elapsedMilliseconds={designElapsedMilliseconds} onRegenerate={regenerateDesign} canRegenerate={Boolean(sceneDescription.trim() && metricRequirements.trim())} onContinue={() => setActiveStep(1)} />
        </div>}
        {activeStep === 1 && <div className="design-workspace">
          <aside className="work-pane input-pane script-pane">
            <header className="pane-toolbar input-toolbar"><div className="pane-heading"><span className="pane-step">第 2 步</span><h2>事件脚本</h2></div></header>
            <div className="context-card"><div><strong>{designResult.eventDesign.eventName}</strong><code>{designResult.eventDesign.eventCode}</code></div></div>
            <form className="script-form" onSubmit={submitTranslation}>
              <label>事件脚本<textarea required disabled={busy} value={eventScript} onChange={(event) => { setEventScript(event.target.value); setTranslationResult(null); setStreamedLogs([]); setIngestionResult(null); setMetricResult(null) }} placeholder="描述一次或多次事件发生时拿到的字段和值。" /></label>
              <div className="input-actions"><button className="primary-button" disabled={busy} type="submit">{busy ? '生成日志预览中…' : '生成日志预览'}</button></div>
            </form>
          </aside>
          <TranslationOutput result={translationResult} logs={streamedLogs} isAnimating={busy} onPrevious={() => setActiveStep(0)} onContinue={() => setActiveStep(2)} />
        </div>}
        {activeStep === 2 && <div className="design-workspace">
          <aside className="work-pane input-pane operation-pane">
            <header className="pane-toolbar input-toolbar"><div className="pane-heading"><span className="pane-step">第 3 步</span><h2>确认入库</h2></div></header>
            <div className="operation-summary"><strong>{translationResult.eventLogs.length} 条事件日志</strong><p>入库前将校验格式、按隐私规则脱敏，并根据 logId 去重。</p></div>
            <div className="input-actions"><button className="primary-button" disabled={busy || translationResult.eventLogs.length === 0} onClick={submitIngestion} type="button">{busy ? '正在入库…' : '脱敏并入库'}</button></div>
          </aside>
          <section className="work-pane output-pane">
            <header className="pane-toolbar"><div className="pane-heading"><h2>日志入库结果</h2><span className={`output-status ${ingestionResult ? 'is-complete' : ''}`}>{ingestionResult ? '处理完成' : '待确认'}</span></div></header>
            <div className="pane-scroll">{ingestionResult ? <IngestionSummary result={ingestionResult} /> : <div className="pane-empty"><span className="empty-sparkle">✓</span><p>确认后，系统会校验并脱敏本批日志，再写入数据库。</p></div>}</div>
            <footer className="pane-footer"><span className="pane-footer-note">日志属性将脱敏后保存至本地数据库。</span><div className="pane-footer-actions"><button className="secondary-button" disabled={busy} onClick={() => setActiveStep(1)} type="button">上一步</button>{ingestionResult && ingestionResult.rejectedCount === 0 && <button className="primary-button" disabled={busy} onClick={() => setActiveStep(3)} type="button">下一步：计算指标 →</button>}</div></footer>
          </section>
        </div>}
        {activeStep === 3 && <div className="design-workspace">
          <aside className="work-pane input-pane operation-pane">
            <header className="pane-toolbar input-toolbar"><div className="pane-heading"><span className="pane-step">第 4 步</span><h2>指标需求</h2></div></header>
            <div className="context-card"><div><strong>{designResult.eventDesign.eventName}</strong><code>{designResult.eventDesign.eventCode}</code></div></div>
            <form className="metric-form" onSubmit={submitMetrics}>
              <label>需要计算的指标<textarea required value={metricRequirements} onChange={(event) => setMetricRequirements(event.target.value)} placeholder="例如：完成次数、充入电量总和、平均时长" /></label>
              <div className="input-actions"><button className="primary-button" disabled={busy} type="submit">{busy ? '计算中…' : '计算指标'}</button></div>
            </form>
          </aside>
          <section className="work-pane output-pane">
            <header className="pane-toolbar"><div className="pane-heading"><h2>指标计算结果</h2><span className={`output-status ${metricResult ? 'is-complete' : ''}`}>{metricResult ? '已完成' : '待计算'}</span></div></header>
            <div className="pane-scroll">{metricResult ? <MetricResults result={metricResult} /> : <div className="pane-empty"><span className="empty-sparkle">∑</span><p>计算结果将在这里展示。</p></div>}</div>
            <footer className="pane-footer"><span className="pane-footer-note">模型生成计算计划，指标值由 Java 根据入库日志计算。</span><div className="pane-footer-actions"><button className="secondary-button" disabled={busy} onClick={() => setActiveStep(2)} type="button">上一步</button></div></footer>
          </section>
        </div>}
      </section>
      {error && <div className="error-banner global-error" role="alert">{error}</div>}
    </main>
  </div>
}
