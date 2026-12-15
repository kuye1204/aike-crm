const sources = ['淘宝', '线下介绍', '海外独立站', '朋友介绍', '其他']
const field = (key, label, options) => ({ key, label, options })
export const bulkSchemas = {
  customers: { name: '客户', fields: [field('customerName','客户名称*'),field('contactName','联系人'),field('phone','电话'),field('wechat','微信'),field('source','来源',sources),field('level','等级',['A','B','C']),field('status','状态',['跟进中','已成交','已付款','暂停','无效']),field('remark','备注')] },
  projects: { name: '项目', fields: [field('customerName','客户名称*'),field('projectName','项目名称*'),field('projectType','项目类型',['逆向抄数','结构设计','外观设计','模具','3D打印','文件转换','其他']),field('source','来源',sources),field('status','状态',['待报价','进行中','已完成','暂停','已取消']),field('price','报价金额（元）'),field('paidAmount','已收金额（元）'),field('description','项目描述'),field('remark','备注'),field('projectImage','图片地址'),field('nasPath','NAS文件夹路径')] }
}

// Excel clipboard TSV supports quoted cells, embedded tabs/newlines, and escaped quotes.
export function parseTsv(text) {
  const rows=[]; let row=[],cell='',quoted=false
  text=text.replace(/^\uFEFF/,'').replace(/\r\n/g,'\n')
  for(let i=0;i<text.length;i++) {
    const c=text[i]
    if(c==='"' && (quoted || cell==='')) {
      if(quoted && text[i+1]==='"') { cell+='"'; i++ } else quoted=!quoted
    } else if(!quoted && (c==='\t'||c==='\n')) {
      row.push(cell);cell='';if(c==='\n'){rows.push(row);row=[]}
    } else cell+=c
  }
  if(quoted) throw new Error('粘贴内容的引号未闭合，请直接导入 Excel 文件')
  row.push(cell); rows.push(row); return rows
}

export function mapTable(matrix, kind) {
  const fields=bulkSchemas[kind].fields
  if(!matrix.length) throw new Error('表格为空')
  const headers=matrix[0].map(v=>String(v??'').trim())
  const indexes=fields.map(f=>headers.indexOf(f.label))
  if(indexes.some(i=>i<0)) throw new Error('表头不匹配，请使用本页下载的模板（第一行为表头）')
  if(new Set(headers.filter(Boolean)).size!==headers.filter(Boolean).length) throw new Error('表头不能重名')
  const rows=[]
  for(let n=1;n<matrix.length;n++) {
    const values=matrix[n]; if(values.every(v=>String(v??'').trim()==='')) continue
    for(let c=0;c<values.length;c++) if(!indexes.includes(c)&&String(values[c]??'').trim()) throw new Error(`第 ${n+1} 行存在模板外的数据列，请核对表头`)
    const row={_row:String(n+1)}
    fields.forEach((f,i)=>{row[f.key]=String(values[indexes[i]]??'').trim()})
    rows.push(row)
  }
  if(!rows.length||rows.length>500) throw new Error('每批请填写 1 至 500 行')
  return rows
}

export async function readExcel(file,kind) {
  if(!file.name.toLowerCase().endsWith('.xlsx')) throw new Error('请选择 .xlsx 文件，旧版 .xls 请另存为 .xlsx')
  if(file.size>5*1024*1024) throw new Error('文件不能超过 5MB')
  const {default:ExcelJS}=await import('exceljs')
  const wb=new ExcelJS.Workbook()
  await wb.xlsx.load(await file.arrayBuffer())
  const sheet=wb.getWorksheet('导入数据')
  if(!sheet) throw new Error('未找到“导入数据”工作表，请使用模板')
  if(sheet.rowCount>5001||sheet.columnCount>30) throw new Error('表格范围过大，请删除多余的行列后重试')
  const matrix=[]
  for(let r=1;r<=sheet.rowCount;r++) {
    const row=[]
    for(let c=1;c<=sheet.columnCount;c++) {
      const value=sheet.getCell(r,c).value
      if(value!==null&&typeof value==='object') throw new Error(`第 ${r} 行、第 ${c} 列含公式、链接或特殊格式，请粘贴为纯文本或数值`)
      row.push(value??'')
    }
    matrix.push(row)
  }
  return mapTable(matrix,kind)
}

export async function exportExcel(kind,rows) {
  const {default:ExcelJS}=await import('exceljs')
  const schema=bulkSchemas[kind], wb=new ExcelJS.Workbook()
  const sheet=wb.addWorksheet('导入数据',{views:[{state:'frozen',ySplit:1}]})
  sheet.columns=schema.fields.map(f=>({header:f.label,key:f.key,width:['description','remark','nasPath'].includes(f.key)?36:22}))
  for(const record of rows) {
    const row={}
    for(const f of schema.fields) {
      const value=record[f.key]
      row[f.key]=['price','paidAmount'].includes(f.key)?Number(value||0):String(value??'')
      if(f.key==='projectType'&&value==='逆向') row[f.key]='逆向抄数'
    }
    sheet.addRow(row)
  }
  sheet.getRow(1).height=30
  sheet.getRow(1).eachCell(c=>{c.font={bold:true,color:{argb:'FFFFFFFF'}};c.fill={type:'pattern',pattern:'solid',fgColor:{argb:'FF244D43'}}})
  sheet.columns.forEach(c=>{c.numFmt=['price','paidAmount'].includes(c.key)?'0.00':'@'})
  sheet.autoFilter={from:{row:1,column:1},to:{row:Math.max(1,sheet.rowCount),column:schema.fields.length}}
  const notes=wb.addWorksheet('填写说明')
  notes.getColumn(1).width=105
  notes.addRows([['此表为当前筛选条件下的全部记录，最多导出 10000 条。'],['导入只新增，不覆盖已有记录；原样导入会提示名称重复。'],['电话、微信等标识按文本保存。项目关联必须是系统中唯一的客户名称。'],['项目已收金额仅为项目字段，不会自动生成收款流水。']])
  const blob=new Blob([await wb.xlsx.writeBuffer()],{type:'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'})
  const url=URL.createObjectURL(blob),a=document.createElement('a')
  a.href=url;a.download=`${schema.name}导出_${new Date().toISOString().slice(0,10)}.xlsx`;a.click();setTimeout(()=>URL.revokeObjectURL(url),10000)
}
