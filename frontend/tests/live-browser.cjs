const fs = require('fs');
const path = require('path');
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:process.env.CHROME_PATH});
 const page=await browser.newPage({viewport:{width:1440,height:1000}});
 const passed=[], errors=[], limitations=[];page.on('pageerror',e=>errors.push(e.message));
 try {
 await page.goto('http://127.0.0.1:5173');
 await page.getByRole('button',{name:'登录，开始找房',exact:true}).click();
 await page.getByRole('tab',{name:'短信登录',exact:true}).click();
 await page.getByPlaceholder('请输入手机号',{exact:true}).fill('19900001135');
 await page.getByPlaceholder('6位验证码').fill('381135');
 await page.getByRole('dialog').getByRole('button',{name:'短信登录',exact:true}).click();
 await page.locator('.room-card').first().waitFor();passed.push('真实页面登录及房源列表');
 await page.waitForTimeout(5000);
 const imgs=await page.locator('.room-card img').evaluateAll(xs=>xs.map(x=>({src:x.src,loaded:x.complete&&x.naturalWidth>0})));
 console.log('Images:',imgs);
 await page.screenshot({path:'frontend/evidence/week2/live-rooms.png',fullPage:true});
 if(!imgs.some(x=>x.loaded))throw Error('本地MinIO图片未加载');passed.push('本地MinIO真实图片加载');
 if(imgs.some(x=>!x.loaded))limitations.push(`${imgs.filter(x=>!x.loaded).length}条旧公网图片未加载，待迁移原始图片资源`);
 await page.getByPlaceholder('最低',{exact:true}).fill('9000');
 await page.getByPlaceholder('最高',{exact:true}).fill('1000');
 await page.getByRole('button',{name:'查找房源',exact:true}).click();
 await page.getByText('最低租金不能大于最高租金',{exact:true}).waitFor();passed.push('非法租金区间提示');
 await page.getByPlaceholder('最低',{exact:true}).fill('');await page.getByPlaceholder('最高',{exact:true}).fill('');
 await page.locator('.room-card').first().click();
 await page.getByRole('button',{name:'预约看房',exact:true}).waitFor();passed.push('房间详情真实接口');
 await page.screenshot({path:'frontend/evidence/week2/live-detail.png',fullPage:true});
 await page.locator('.el-drawer__close-btn').click();
 await page.getByRole('button',{name:'我的预约',exact:true}).click();
 await page.getByText('已取消',{exact:true}).first().waitFor();passed.push('真实取消预约状态展示');
 await page.getByRole('button',{name:'浏览记录',exact:true}).click();
 await page.locator('.room-card').first().waitFor();passed.push('真实浏览历史展示');
 await page.setViewportSize({width:390,height:844});await page.waitForTimeout(300);
 if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error('移动端横向溢出');
 passed.push('390px移动布局');await page.screenshot({path:'frontend/evidence/week2/live-mobile.png',fullPage:true});
 if(errors.length)throw Error(errors.join(';'));
 } finally {
 fs.writeFileSync('frontend/evidence/week2/live-browser-results.json',JSON.stringify({date:new Date().toISOString(),mode:'real browser, no route mocks, real backend and MinIO; Redis test OTP',passed,pageErrors:errors,limitations},null,2));
 await browser.close();console.log(passed);
 }
})().catch(e=>{console.error(e);process.exit(1)});
