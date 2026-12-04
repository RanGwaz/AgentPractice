import { useEffect, useRef, useState } from 'react'

const workflowSteps = [
  { title: '点位设计', description: '描述场景与指标' },
  { title: '日志预览', description: '生成事件样例' },
  { title: '确认入库', description: '校验并脱敏' },
  { title: '指标结果', description: '查看计算结果' },
]

const propertyLabels = {
  vin: '车辆 VIN',
  vehicleVin: '车辆 VIN',
  licensePlate: '车牌号',
  mobile: '用户手机号',
  phone: '用户手机号',
  tspAccountId: 'TSP 账号',
  chargeMode: '充电模式',
  chargeResult: '充电结果',
  chargedEnergyKwh: '充入电量（kWh）',
  durationMinutes: '充电时长（分钟）',
}

function formatTime(value) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value || '时间待确认'
  return new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }).format(date)
}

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
        <button type="button" disabled={!markdown} onClick={copyMarkdown}>{copied ? '已复制' : '一键复制'}</button>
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
      {design?.complete && <button className="primary-button" type="button" onClick={onContinue}>下一步：日志预览</button>}
    </footer>
  </section>
}

function LogPreview({ logs, design }) {
  if (!logs?.length) return null
  return <section className="preview-section">
    <div className="preview-heading">
      <div>
        <span className="eyebrow">日志预览</span>
        <h3>{logs.length} 条事件日志</h3>
      </div>
      <span className="event-code">{design?.eventCode}</span>
    </div>
    <div className="log-list">
      {logs.map((log, index) => <article className="log-card" key={log.logId || index}>
        <div className="log-heading">
          <span className="log-index">{String(index + 1).padStart(2, '0')}</span>
          <div className="log-title">
            <strong>{design?.eventName || log.eventName}</strong>
            <span>{formatTime(log.eventTime)}</span>
          </div>
          <span className="log-id">{log.logId}</span>
        </div>
        <dl className="property-grid">
          {Object.entries(log.properties || {}).map(([key, value]) => <div className="property-item" key={key}>
            <dt>{propertyLabels[key] || key}</dt>
            <dd>{value == null || value === '' ? '—' : String(value)}</dd>
          </div>)}
        </dl>
      </article>)}
    </div>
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
  const [ingestionResult, setIngestionResult] = useState(null)
  const [metricResult, setMetricResult] = useState(null)
  const designFormRef = useRef(null)

  async function request(path, body) {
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
      setBusy(false)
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
    const result = await request('translate', { eventScript, eventDesign: designResult.eventDesign })
    if (!result) return
    setTranslationResult(result)
    setIngestionResult(null)
    setMetricResult(null)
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
    setIngestionResult(null)
    setMetricResult(null)
  }

  function canOpenStep(index) {
    if (index === 0) return true
    if (index === 1) return Boolean(designResult)
    if (index === 2) return Boolean(translationResult)
    return Boolean(ingestionResult)
  }

  return <div className="app-shell">
    <header className="topbar">
      <a className="brand" href="#top">埋点设计工作台</a>
      <button className="reset-button" onClick={resetWorkflow} type="button">新建流程</button>
    </header>
    <main className="workspace" id="top">
      <div className="page-heading">
        <div>
          <span className="eyebrow">EVENT WORKFLOW</span>
          <h1>从业务场景到指标结果</h1>
        </div>
        <span className="step-counter">步骤 {activeStep + 1} / 4</span>
      </div>
      <nav className="stepper" aria-label="埋点处理步骤">
        {workflowSteps.map((step, index) => <button className={`stepper-item ${activeStep === index ? 'active' : ''} ${index < activeStep ? 'complete' : ''}`} disabled={!canOpenStep(index)} onClick={() => { setActiveStep(index); setError('') }} key={step.title} type="button">
          <span className="step-number">{index < activeStep ? '✓' : index + 1}</span>
          <span className="step-copy"><strong>{step.title}</strong><small>{step.description}</small></span>
        </button>)}
      </nav>
      <section className={`work-card ${activeStep === 0 ? 'design-work-card' : ''}`}>
        {activeStep === 0 && <div className="design-workspace">
          <aside className="design-input-panel">
            <div className="section-heading">
              <div><span className="eyebrow">第 1 步</span><h2>设计输入</h2></div>
            </div>
            <form ref={designFormRef} onSubmit={submitDesign}>
              <label>业务场景<textarea required value={sceneDescription} onChange={(event) => editDesignInput(setSceneDescription, event.target.value)} placeholder="说明业务动作、触发时间和需要采集的车辆或用户字段" /></label>
              <label>指标需求<textarea required value={metricRequirements} onChange={(event) => editDesignInput(setMetricRequirements, event.target.value)} placeholder="例如：完成次数、充入电量总和、平均时长" /></label>
              <label>数据字典 <span>可选</span><textarea value={dataDictionary} onChange={(event) => editDesignInput(setDataDictionary, event.target.value)} placeholder="字段名、类型、业务含义和单位" /></label>
              <div className="form-actions"><button className="primary-button" disabled={busy} type="submit">{busy ? '正在生成…' : '生成设计文档'}</button></div>
            </form>
          </aside>
          <DesignDocument design={designResult?.eventDesign} streamText={designDraftText} isStreaming={busy} completedAt={designCompletedAt} elapsedMilliseconds={designElapsedMilliseconds} onRegenerate={regenerateDesign} canRegenerate={Boolean(sceneDescription.trim() && metricRequirements.trim())} onContinue={() => setActiveStep(1)} />
        </div>}
        {activeStep === 1 && <>
          <div className="section-heading">
            <div><span className="eyebrow">第 2 步</span><h2>把事件脚本整理成日志</h2></div>
          </div>
          <div className="context-card"><span>当前事件</span><strong>{designResult.eventDesign.eventName}</strong><code>{designResult.eventDesign.eventCode}</code></div>
          <form onSubmit={submitTranslation}>
            <label>事件脚本<textarea required value={eventScript} onChange={(event) => { setEventScript(event.target.value); setTranslationResult(null); setIngestionResult(null); setMetricResult(null) }} placeholder="描述事件发生时拿到的字段和值。模型会按点位设计整理日志，敏感值在预览中保持明文。" /></label>
            <div className="form-actions"><button className="primary-button" disabled={busy} type="submit">{busy ? '正在整理…' : '生成日志预览'}</button></div>
          </form>
          {translationResult && <>
            <LogPreview logs={translationResult.eventLogs} design={designResult.eventDesign} />
            <div className="notice-card">预览保留脚本提供的业务值。确认入库后，系统会按规则脱敏敏感字段。</div>
            <div className="form-actions"><button className="primary-button" onClick={() => setActiveStep(2)} type="button">继续：确认入库</button></div>
          </>}
        </>}
        {activeStep === 2 && <>
          <div className="section-heading">
            <div><span className="eyebrow">第 3 步</span><h2>确认日志并入库</h2></div>
          </div>
          <div className="ingest-intro"><strong>{translationResult.eventLogs.length} 条日志</strong><span>提交后将校验格式、去重、脱敏并写入本地数据库。</span></div>
          <LogPreview logs={translationResult.eventLogs} design={designResult.eventDesign} />
          <div className="form-actions"><button className="primary-button" disabled={busy || translationResult.eventLogs.length === 0} onClick={submitIngestion} type="button">{busy ? '正在处理…' : '脱敏并入库'}</button></div>
          <IngestionSummary result={ingestionResult} />
          {ingestionResult && ingestionResult.rejectedCount === 0 && <div className="form-actions"><button className="primary-button" onClick={() => setActiveStep(3)} type="button">继续：计算指标</button></div>}
        </>}
        {activeStep === 3 && <>
          <div className="section-heading">
            <div><span className="eyebrow">第 4 步</span><h2>计算并查看业务指标</h2></div>
          </div>
          <div className="context-card"><span>计算范围</span><strong>{designResult.eventDesign.eventName}</strong><code>{designResult.eventDesign.eventCode}</code></div>
          <form onSubmit={submitMetrics}>
            <label>指标需求<textarea required value={metricRequirements} onChange={(event) => setMetricRequirements(event.target.value)} placeholder="描述要计算的事件数、总和或平均值" /></label>
            <div className="form-actions"><button className="primary-button" disabled={busy} type="submit">{busy ? '正在计算…' : '计算指标'}</button></div>
          </form>
          <MetricResults result={metricResult} />
        </>}
        {error && <div className="error-banner" role="alert">{error}</div>}
      </section>
    </main>
  </div>
}
