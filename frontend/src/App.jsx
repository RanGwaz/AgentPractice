import { useState } from 'react'

const stages = [
  { id: 'design', name: 'AI 设计点位' },
  { id: 'translate', name: '脚本转日志' },
  { id: 'ingest', name: '日志接收' },
  { id: 'metrics', name: '指标计算' },
]

function Result({ value }) {
  if (!value) return null
  return <section className="result-panel"><div className="result-title">处理结果</div><pre>{JSON.stringify(value, null, 2)}</pre></section>
}

export default function App() {
  const [activeStage, setActiveStage] = useState('design')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [designResult, setDesignResult] = useState(null)
  const [translationResult, setTranslationResult] = useState(null)
  const [logsJson, setLogsJson] = useState('[]')
  const [stageResults, setStageResults] = useState({})
  const [sceneDescription, setSceneDescription] = useState('')
  const [metricRequirements, setMetricRequirements] = useState('')
  const [dataDictionary, setDataDictionary] = useState('')
  const [eventScript, setEventScript] = useState('')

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
      setStageResults((current) => ({ ...current, [path]: result }))
      if (path === 'design') setDesignResult(result)
      if (path === 'translate') {
        setTranslationResult(result)
        setLogsJson(JSON.stringify(result.eventLogs || [], null, 2))
      }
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
    await request('design', { sceneDescription, metricRequirements, dataDictionary })
  }

  async function submitTranslation(event) {
    event.preventDefault()
    if (!designResult?.eventDesign) {
      setError('请先完成阶段 1 的点位设计。')
      return
    }
    await request('translate', { eventScript, eventDesign: designResult.eventDesign })
  }

  async function submitIngest(event) {
    event.preventDefault()
    try {
      const eventLogs = JSON.parse(logsJson)
      if (!Array.isArray(eventLogs)) throw new Error('日志内容必须是 JSON 数组。')
      await request('logs', { eventLogs })
    } catch (parseError) {
      setError(parseError.message || '日志 JSON 格式无效。')
    }
  }

  async function submitMetrics(event) {
    event.preventDefault()
    await request('metrics', { metricRequirements })
  }

  function resetWorkflow() {
    setActiveStage('design')
    setBusy(false)
    setError('')
    setDesignResult(null)
    setTranslationResult(null)
    setLogsJson('[]')
    setStageResults({})
    setSceneDescription('')
    setMetricRequirements('')
    setDataDictionary('')
    setEventScript('')
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="#top">AgentPractice</a>
        <button className="reset-button" onClick={resetWorkflow} type="button">清空</button>
      </header>
      <main className="workspace" id="top">
        <nav className="stage-nav" aria-label="处理阶段">
          {stages.map((stage, index) => <button className={activeStage === stage.id ? 'active' : ''} onClick={() => { setActiveStage(stage.id); setError('') }} key={stage.id} type="button"><span>{index + 1}</span>{stage.name}</button>)}
        </nav>
        <div className="stage-content">
          {activeStage === 'design' && <form onSubmit={submitDesign}>
            <h1>AI 设计点位</h1>
            <label>场景描述<textarea required value={sceneDescription} onChange={(event) => setSceneDescription(event.target.value)} placeholder="描述业务场景与用户动作" /></label>
            <label>指标需求<textarea required value={metricRequirements} onChange={(event) => setMetricRequirements(event.target.value)} placeholder="描述需要统计的业务指标" /></label>
            <label>数据字典 <span>可选</span><textarea value={dataDictionary} onChange={(event) => setDataDictionary(event.target.value)} placeholder="字段名称、类型与含义" /></label>
            <button className="primary-button" disabled={busy} type="submit">{busy ? '处理中…' : '生成点位设计'}</button>
            <Result value={designResult} />
          </form>}
          {activeStage === 'translate' && <form onSubmit={submitTranslation}>
            <h1>脚本转日志</h1>
            <div className="context-note">{designResult?.eventDesign?.eventName ? `当前设计：${designResult.eventDesign.eventName}` : '请先完成阶段 1 的点位设计'}</div>
            <label>事件脚本<textarea required value={eventScript} onChange={(event) => setEventScript(event.target.value)} placeholder="粘贴需要转换的事件脚本描述" /></label>
            <button className="primary-button" disabled={busy} type="submit">{busy ? '处理中…' : '转换为日志'}</button>
            <Result value={translationResult} />
          </form>}
          {activeStage === 'ingest' && <form onSubmit={submitIngest}>
            <h1>日志接收</h1>
            <div className="context-note">自动脱敏、格式校验、重复检查并写入本地 H2。</div>
            <label>事件日志 JSON<textarea className="json-input" required value={logsJson} onChange={(event) => setLogsJson(event.target.value)} spellCheck="false" /></label>
            {translationResult && <button className="secondary-button" onClick={() => setLogsJson(JSON.stringify(translationResult.eventLogs || [], null, 2))} type="button">载入阶段 2 结果</button>}
            <button className="primary-button" disabled={busy} type="submit">{busy ? '处理中…' : '校验并入库'}</button>
            <Result value={stageResults.logs} />
          </form>}
          {activeStage === 'metrics' && <form onSubmit={submitMetrics}>
            <h1>指标计算</h1>
            <div className="context-note">支持事件计数、求和、平均值和去重计数。</div>
            <label>指标需求<textarea required value={metricRequirements} onChange={(event) => setMetricRequirements(event.target.value)} placeholder="描述指标、事件、时间范围或筛选条件" /></label>
            <button className="primary-button" disabled={busy} type="submit">{busy ? '处理中…' : '解析并计算'}</button>
            <Result value={stageResults.metrics} />
          </form>}
          {error && <div className="error-banner" role="alert">{error}</div>}
        </div>
      </main>
    </div>
  )
}
