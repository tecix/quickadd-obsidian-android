const moment = require('moment'); require('moment/locale/vi');
const fmts = ["YYYY-MM-DD","YYYY-MM-DD dddd","dddd, MMMM Do YYYY","gggg-[W]ww","GGGG-[W]WW","YYYY/MM/YYYY-MM-DD","HH:mm","h:mm A","ddd D MMM YY","Q Qo DDD DDDD wo Wo","[Week] w","E e d","kk:mm:ss.SSS","yyyy/yyyy-[W]WW","y yy yyy yo"];
const dates = ["2026-12-13T22:04:00","2027-01-01T00:05:00","2026-12-31T12:00:00","2021-01-03T09:09:09","2024-02-29T18:30:00","2025-12-29T07:00:00"];
const out=[];
for (const loc of ["en","vi"]) for (const d of dates) for (const f of fmts) out.push([loc,d,f,moment(d).locale(loc).format(f)]);
console.log(JSON.stringify(out));
