/** 下载后端返回的二进制文件（Excel 等） */
export async function downloadFile(url, filename) {
  const token = localStorage.getItem('lab_token')
  const res = await fetch(url, { headers: token ? { Authorization: `Bearer ${token}` } : {} })
  if (!res.ok) {
    let msg = `导出失败（HTTP ${res.status}）`
    try {
      const data = await res.json()
      if (data?.message) msg = data.message
    } catch { /* 非 JSON */ }
    throw new Error(msg)
  }
  const blob = await res.blob()
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = filename || 'export.xlsx'
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  setTimeout(() => URL.revokeObjectURL(link.href), 2000)
}