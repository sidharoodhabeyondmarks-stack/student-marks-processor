const $ = (id) => document.getElementById(id);
let students = [];
let batchCount = 0;
const grades = ['A+','A','B','C','D','F'];

function toast(message){const t=$('toast');t.textContent=message;t.classList.add('show');setTimeout(()=>t.classList.remove('show'),2600)}
async function api(url, data){
  const options = data ? {method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams(data)} : {};
  const response=await fetch(url,options);
  const result=await response.json().catch(()=>({}));
  if(!response.ok) throw new Error(result.error || 'Request failed');
  return result;
}
async function loadStudents(){try{students=await api('/api/students');render()}catch(e){toast(e.message)}}
function escapeHtml(s){return String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))}
function render(){
  const n=students.length, avg=n?students.reduce((a,s)=>a+s.average,0)/n:0;
  const passed=students.filter(s=>s.average>=50).length, present=students.filter(s=>s.present).length;
  $('totalStudents').textContent=n;$('classAverage').innerHTML=avg.toFixed(1)+'<span>%</span>';
  $('passRate').innerHTML=(n?Math.round(passed/n*100):0)+'<span>%</span>';
  $('attendanceRate').innerHTML=(n?Math.round(present/n*100):0)+'<span>%</span>';
  $('attendanceCount').textContent=`${present} present · ${n-present} absent`;$('heroAverage').textContent=n?avg.toFixed(1)+'%':'—';
  $('reportCount').textContent=`${n} RECORDS`;
  $('emptyState').classList.toggle('hidden',n>0);$('reportContent').classList.toggle('hidden',n===0);
  renderTable();renderGrades();renderTop();renderAttendance();
}
function renderTable(){
 const q=$('searchInput').value.toLowerCase(),g=$('gradeFilter').value;
 const list=students.filter(s=>s.name.toLowerCase().includes(q)&&(!g||s.grade===g));
 $('studentRows').innerHTML=list.map(s=>`<tr><td><span class="rank-chip">#${s.rank}</span></td><td><span class="student-name">${escapeHtml(s.name)}</span></td><td><b>${s.total.toFixed(1)}</b></td><td>${s.average.toFixed(1)}%</td><td><span class="grade-chip grade-${s.grade}">${s.grade}</span></td><td>${s.present?'Present':'Absent'}</td><td class="row-actions"><button title="Edit" onclick="editStudent(${s.id})">✎</button><button title="Delete" onclick="deleteStudent(${s.id})">⌫</button></td></tr>`).join('')||'<tr><td colspan="7" class="chart-empty">No matching students found.</td></tr>';
}
function renderGrades(){
 const counts=Object.fromEntries(grades.map(g=>[g,students.filter(s=>s.grade===g).length]));
 $('gradeChart').innerHTML=students.length?grades.map(g=>`<div class="grade-line"><b>${g}</b><div class="grade-track"><div class="grade-fill" style="width:${counts[g]/students.length*100}%"></div></div><b>${counts[g]}</b></div>`).join(''):'<div class="chart-empty">Add student results to see grade analytics.</div>';
}
function renderTop(){
 const top=[...students].sort((a,b)=>b.total-a.total).slice(0,3);
 $('topStudents').innerHTML=top.length?top.map((s,i)=>`<div class="top-item"><div class="medal">${['1','2','3'][i]}</div><div class="top-meta"><b>${escapeHtml(s.name)}</b><small>Rank #${s.rank} · Grade ${s.grade}</small></div><div class="top-score">${s.total.toFixed(1)}<small style="color:var(--muted);font-size:9px"> / 300</small></div></div>`).join(''):'<div class="chart-empty">Your top students will appear here.</div>';
}
function renderAttendance(){
 $('attendanceList').innerHTML=students.length?students.map(s=>`<div class="attendance-item"><b>${escapeHtml(s.name)}</b><button class="${s.present?'present':'absent'}" onclick="toggleAttendance(${s.id},${!s.present})">${s.present?'✓ Present':'× Absent'}</button></div>`).join(''):'<div class="chart-empty">Attendance records will appear here.</div>';
}
function createStudentForm(i){
 return `<div class="student-entry"><div class="entry-title"><b>Student ${i+1}</b><span>DETAILS / MARKS</span></div><div class="entry-grid"><label>Full name<input name="name" placeholder="Enter student name" maxlength="80" required></label><label>Subject 1<input name="mark1" type="number" min="0" max="100" step="0.01" placeholder="0–100" required></label><label>Subject 2<input name="mark2" type="number" min="0" max="100" step="0.01" placeholder="0–100" required></label><label>Subject 3<input name="mark3" type="number" min="0" max="100" step="0.01" placeholder="0–100" required></label><label>Attendance<select name="present"><option value="true">Present</option><option value="false">Absent</option></select></label></div></div>`;
}
function generateForms(count){
 batchCount=count;$('generatedForms').innerHTML=Array.from({length:count},(_,i)=>createStudentForm(i)).join('');
 $('formActions').classList.remove('hidden');$('generatedForms').scrollIntoView({behavior:'smooth',block:'nearest'});
}
$('generateBtn').addEventListener('click',()=>{const n=Number($('studentCount').value);if(!Number.isInteger(n)||n<1||n>100){toast('Enter a number from 1 to 100.');return}generateForms(n)});
$('cancelBatchBtn').addEventListener('click',()=>{$('generatedForms').innerHTML='';$('formActions').classList.add('hidden')});
$('saveBatchBtn').addEventListener('click',async()=>{
 const forms=[...$('generatedForms').querySelectorAll('.student-entry')];
 if(forms.length!==batchCount)return;
 try{
  const records=forms.map((f)=>{
  const get=(name)=>f.querySelector(`[name="${name}"]`).value;
  return {
    name:get('name'),
    mark1:get('mark1'),
    mark2:get('mark2'),
    mark3:get('mark3'),
    present:get('present')
  };
});
  for(const r of records){if(!r.name.trim())throw new Error('Every student needs a name.');for(const k of ['mark1','mark2','mark3']){const v=Number(r[k]);if(!Number.isFinite(v)||v<0||v>100)throw new Error('Marks must be between 0 and 100.')}} 
  $('saveBatchBtn').disabled=true;
  for(const r of records)await api('/api/add',r);
  $('generatedForms').innerHTML='';$('formActions').classList.add('hidden');await loadStudents();toast(`${records.length} student record(s) saved.`);
 }catch(e){toast(e.message)}finally{$('saveBatchBtn').disabled=false}
});
$('quickAddBtn').addEventListener('click',()=>{ $('studentCount').value=1;generateForms(1);$('generatedForms').scrollIntoView({behavior:'smooth'})});
$('searchInput').addEventListener('input',renderTable);$('gradeFilter').addEventListener('change',renderTable);
window.editStudent=(id)=>{
 const s=students.find(x=>x.id===id);if(!s)return;
 $('editId').value=s.id;$('editName').value=s.name;$('editM1').value=s.mark1;$('editM2').value=s.mark2;$('editM3').value=s.mark3;$('editPresent').value=String(s.present);
 $('editDialog').showModal();
};
$('saveEditBtn').addEventListener('click',async()=>{
 try{const data={id:$('editId').value,name:$('editName').value,mark1:$('editM1').value,mark2:$('editM2').value,mark3:$('editM3').value,present:$('editPresent').value};await api('/api/update',data);$('editDialog').close();await loadStudents();toast('Student record updated.')}catch(e){toast(e.message)}
});
window.deleteStudent=async(id)=>{if(!confirm('Delete this student record?'))return;try{await api('/api/delete',{id});await loadStudents();toast('Student record deleted.')}catch(e){toast(e.message)}};
window.toggleAttendance=async(id,present)=>{const s=students.find(x=>x.id===id);if(!s)return;try{await api('/api/update',{id,name:s.name,mark1:s.mark1,mark2:s.mark2,mark3:s.mark3,present:String(present)});await loadStudents();toast('Attendance updated.')}catch(e){toast(e.message)}};
$('exportBtn').addEventListener('click',()=>{
 if(!students.length){toast('There are no records to export.');return}
 const rows=[['Rank','Student Name','Subject 1','Subject 2','Subject 3','Total','Average','Grade','Attendance'],...students.map(s=>[s.rank,s.name,s.mark1,s.mark2,s.mark3,s.total,s.average,s.grade,s.present?'Present':'Absent'])];
 const csv=rows.map(r=>r.map(v=>'"'+String(v).replace(/"/g,'""')+'"').join(',')).join('\r\n');
 const blob=new Blob([csv],{type:'text/csv;charset=utf-8;'}),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download='student-performance-report.csv';a.click();URL.revokeObjectURL(url);toast('CSV report downloaded.');
});
$('printBtn').addEventListener('click',()=>{if(!students.length){toast('Add student records before printing.');return}window.print()});
$('themeBtn').addEventListener('click',()=>{document.body.classList.toggle('dark');localStorage.setItem('spm-theme',document.body.classList.contains('dark')?'dark':'light')});
if(localStorage.getItem('spm-theme')==='dark')document.body.classList.add('dark');
loadStudents();
