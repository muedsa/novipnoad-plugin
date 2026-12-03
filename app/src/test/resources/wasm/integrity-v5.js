<script type="text/javascript">
/*-- 关闭loading动画，childNode中可调用 --*/
function showthis() {
    $('#loading').hide();
	$('#player').show();
}

/*-- 加载播放器 --*/
function player() {
    // 请求参数
    const player = '/v1/player.php';
    //
    var params = [];
    params['id'] = 'ftn-1795690810';
    params['danmakuId'] = '';
    params['fansub'] = '';
    params['device'] = '896d1d217bec1f886b111c4a';
    params['disable_danmaku'] = '';
    params['refuse_danmaku'] = '';
    var qs = [];
    for (var key in params) {
        if (params[key]) {
            qs.push(key + '=' + params[key]);
        }
    }
    //
    const url = player + '?' + qs.join('&');
    // 加载播放页框架
    document.getElementById('player').innerHTML = '<iframe id="play_iframe" src="' + url + '" width="100%" height="100%" allowTransparency="true" allowfullscreen="true" frameborder="0" scrolling="no"></iframe>';
    // 外部播放页显示Loading动画
    if (url.indexOf('player.php') == -1) {
        setTimeout(function () {
            $('#loading').hide();
            $('#player').show();
        }, 2500);
    }
}

window.addEventListener('message', function(e) {
    var iframe = document.getElementById('play_iframe');
    if (!iframe || e.source !== iframe.contentWindow) return;
    if (e.data && e.data.action === 'READY') {
        if (typeof __ === 'function') __();
    }
});

/*-- 是否启用地区限制 --*/
const regionLock = 0; // 1：启用，0：关闭
const regions = '';
//
if (regionLock === 0 || !regions) {
    player()
} else {
    $.getScript('//open.novipnoad.uk/api/geoip.js').then(function () {
        var customRule = ipLocation.loc && (ipLocation.loc.match(eval('/' + regions + '/i')) != null);
        if (!customRule) {
            player() // pass
        } else {
            setTimeout(function () {
                $('#loading').hide();
                $('#error').addClass('failed');
                $('#error').html('<div id="errotl">此视频无法在您所在的国家/地区播放！</div>');
                $('#error').fadeIn('slow');
            }, 1500)
        }
    })
}

/*-- 浏览器完整性检查 --*/
function __() {
    (function(){try {var w=typeof window!=='undefined'?window:this;if(typeof w.WebAssembly==='undefined'||typeof w.WebAssembly.Instance!=='function')return;if(Function.prototype.toString.call(w.WebAssembly.Instance).indexOf('[native code]')===-1)return;var M=[(function(){try{var d=window.document,p=d.createElement('div'),c1=d.createElement('div'),c2=d.createElement('div'),c3=d.createElement('div');p.style.cssText='display:grid;width:272px;position:absolute;visibility:hidden;box-sizing:content-box!important;margin:0!important;padding:0!important;border:0!important;';p.style.gridTemplateColumns='62px 1fr 74px';c1.style.cssText='min-width:0;box-sizing:content-box!important;margin:0!important;padding:0!important;border:0!important;';c2.style.cssText='min-width:0;box-sizing:content-box!important;margin:0!important;padding:0!important;border:0!important;';c3.style.cssText='min-width:0;box-sizing:content-box!important;margin:0!important;padding:0!important;border:0!important;';p.appendChild(c1);p.appendChild(c2);p.appendChild(c3);(d.body||d.documentElement).appendChild(p);var w=c2.offsetWidth;(d.body||d.documentElement).removeChild(p);return w;}catch(e){return 0;}})(),(function(){try{var c=window.document.createElement('canvas');c.width=40;c.height=40;var g=c.getContext('2d');if(!g||typeof g.createLinearGradient!=='function')return 0;var l=g.createLinearGradient(0,0,40,40);l.addColorStop(0,'#ff0000');l.addColorStop(1,'#0000ff');g.fillStyle=l;g.fillRect(0,0,40,40);var a=g.getImageData(10,10,1,1).data,b=g.getImageData(30,30,1,1).data;var okA=(a[0]-a[2]>60&&a[3]>200),okB=(b[2]-b[0]>60&&b[3]>200);var el=window.Node?window.Node.ELEMENT_NODE:1;return(okA&&okB)?(12067*5*el+3):0;}catch(e){return 0;}})(),(function(){try{var T=window.EventTarget,N=window.Node,E=window.Element,D=window.HTMLDivElement;if(!T||!N||!E||!D)return 0;var c1=T.prototype.isPrototypeOf(N.prototype),c2=N.prototype.isPrototypeOf(E.prototype),c3=E.prototype.isPrototypeOf(D.prototype),fn=window.Storage&&typeof window.Storage.prototype.setItem==='function';var el=window.Node?window.Node.ELEMENT_NODE:1;return(c1&&c2&&c3&&fn)?(13899*3*el+0):0;}catch(e){return 0;}})(),(function(){try{var d=window.document,s=d.createElement('style');s.textContent='div#r_201aff>.c_962dc8{width:156px!important;}.c_962dc8{width:87px!important;}';(d.head||d.documentElement).appendChild(s);var r=d.createElement('div');r.id='r_201aff';var i=d.createElement('div');i.className='c_962dc8';i.style.cssText='position:absolute;visibility:hidden;box-sizing:content-box!important;margin:0!important;padding:0!important;border:0!important;';r.appendChild(i);(d.body||d.documentElement).appendChild(r);var w=i.offsetWidth;(d.body||d.documentElement).removeChild(r);(d.head||d.documentElement).removeChild(s);return w;}catch(e){return 0;}})(),(function(){try{var w=window,loc=w.location||{};var p=loc.protocol||'';var okProto=(p==='https:'||p==='http:'||p==='file:');var notAbout=(loc.href||'').indexOf('about:')!==0;var validHost=(p==='file:'||(loc.host&&loc.host.length>0));var isSrcdoc=false;try{var fe=w.frameElement;isSrcdoc=!!(fe&&typeof fe.hasAttribute==='function'&&fe.hasAttribute('srcdoc'));}catch(feErr){isSrcdoc=false;}var el=window.Node?window.Node.ELEMENT_NODE:1;return(okProto&&notAbout&&validHost&&!isSrcdoc)?(17175*5*el+4):0;}catch(e){return 0;}})()];var s=(function(m){var h=0x811c9dc5;for(var k=0;k<m.length;k++){h=Math.imul(h^m[k],16777619);h=(h<<13)|(h>>>19);}return h|0;})(M);var raw=w.atob('AGFzbQEAAAABEgNgBH9/f38AYAJ/fwF/YAF/AAIXAgNlbnYEYXV0aAAAA2VudgRzdGVwAAEDBwYBAQEBAQIEBAFwAAQFAwEAAQcQAgNydW4ABwZtZW1vcnkCAAkKAQBBAAsEAgMEBQqAAgYNACAAQQ13IAFBEWxzCw0AIABBB3ggAUEfbGoLDQAgACABQTVsc0EFdwsRACAAIAFBCXdqQdq06dIFcwsiAQF/IAAgASAAIAFzQQNxEQEAIQIgAiACQfsBcHNB/wFxC54BAQV/QYwDIAA2AgBBACEBQYYBIQICQANAIAEgAk8NASABQYwDKAIAEAEhAEGMAyAANgIAIAAgARAGIQVBgAIgAWohBCAELQAAIAVzLQAAIQMgBCADOgAAIAFBAWohAQwACwtBjANBADYCAEGAAkEoQagCQd4AEABBACEBQZADIQICQANAIAEgAk8NASABQQA6AAAgAUEBaiEBDAALCwsLlAMCAEEAC4AC54W2atzjwloGPn4ccMdo3q2SUc8LPDm9YIemTyqvqQG1GAPZXqdA6QiskPcsQuT6vy9uScsyH4K7AEcdNiaL0oRL9Lm4dwlZOgxNBfnXqtGhvCHiHtX7WOUnXTDxzslzVXryGin/tHwWIlvB4KjufYMTkZ03CgJ/FUp7TtjWzP3KcupvsJTvdSSfSJ5cq8MgcTXQ8M1GFPhtjg1FU6Vro2mzlcAPxKJ4Q43hdCvIbNOKFz1nZgTb38aGQWOBtxmA6JM4Lu1huj9X2lRENIkOiCXddvZlmLEbEOu+mxIH7Pxfmeb+xZrzpIyXljOuj3lSsi31UEyg1JxiVjsjZBExKABBgAILhgG1gQCndE8wsu7NaCuMp0pzn9+FGobzz4BaBvLNh8zDzl3p2ymaQ7TDKGQFdNAY606aNLdQkkSQM5WnkAcDOHBpy37WrDInzLYzS7CwbqYd5d+qv7FR0HhPDEgsiNMl2IOv1gS1ocfz5no3x+I26LMs/0sNGwUzdh56g7r/siMpO8V1t3jUug==');var bytes=new Uint8Array(raw.length);for(var i=0;i<raw.length;i++){bytes[i]=raw.charCodeAt(i);}var mod=new w.WebAssembly.Module(bytes);var envObj={step:function(i,state){var m=M[i%M.length];var s=(Math.imul(state,16777619)^m^Math.imul(i,1013904223));s=(s<<7)|(s>>>25);return s|0;},auth:function(cp,cl,vp,vl){var mem=new Uint8Array(inst.exports.memory.buffer);var ck='',vk='';for(var i=0;i<cl;i++)ck+=String.fromCharCode(mem[cp+i]);for(var j=0;j<vl;j++)vk+=String.fromCharCode(mem[vp+j]);if(w.top!==w.self&&w.sessionStorage){w.sessionStorage.setItem('vkey',vk);}var f=w.document.getElementById('play_iframe');if(f&&f.contentWindow){f.contentWindow.postMessage({action:'AUTH',ckey:ck},'*');}if(typeof w.testAuthSuccess!=='undefined'){w.testAuthSuccess=(ck.length===40);}}};var inst=new w.WebAssembly.Instance(mod,{env:envObj});inst.exports.run(s);} catch(e) {}})();
}
