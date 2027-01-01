#include <cstdio>
#include <cstdlib>
#include <cmath>
#include <vector>
#include <string>
#include <algorithm>
#define STB_TRUETYPE_IMPLEMENTATION
#include "/sdcard/沉静式音乐模组开发/musicmod-6.5.6/src/stb_truetype.h"
static std::vector<unsigned int> cps(const std::string &s){std::vector<unsigned int> o;size_t i=0;while(i<s.size()){unsigned char c=s[i];if(c<0x80){o.push_back(c);i++;}else if((c>>5)==0x6&&i+1<s.size()){o.push_back(((c&0x1F)<<6)|(s[i+1]&0x3F));i+=2;}else if((c>>4)==0xE&&i+2<s.size()){o.push_back(((c&0xF)<<12)|((s[i+1]&0x3F)<<6)|(s[i+2]&0x3F));i+=3;}else if((c>>3)==0x1E&&i+3<s.size()){o.push_back(((c&0x7)<<18)|((s[i+1]&0x3F)<<12)|((s[i+2]&0x3F)<<6)|(s[i+3]&0x3F));i+=4;}else{o.push_back('?');i++;}}return o;}
int main(){
  FILE *fp=fopen("/sdcard/沉静式音乐模组开发/musicmod-6.5.6/mod/fonts/LXGWWenKai-Regular.ttf","rb");
  fseek(fp,0,SEEK_END); long n=ftell(fp); fseek(fp,0,SEEK_SET);
  std::vector<unsigned char> buf(n); fread(buf.data(),1,n,fp); fclose(fp);
  stbtt_fontinfo f; stbtt_InitFont(&f, buf.data(), 0);
  const float raster=66.0f, scale=stbtt_ScaleForPixelHeight(&f,raster);
  int asc=0,desc=0,gap=0; stbtt_GetFontVMetrics(&f,&asc,&desc,&gap);
  const float lineH=(asc-desc)*scale+2.0f, lineStep=lineH*1.10f;
  struct Res{ float w,h; };
  auto measure=[&](const char *t)->Res{
    auto v=cps(t); float pen=0, mnx=1e9f, mxx=-1e9f, mny=1e9f, mxy=-1e9f;
    for(unsigned cp:v){ int a=0,l=0; stbtt_GetCodepointHMetrics(&f,(int)cp,&a,&l);
      int x0,y0,x1,y1; stbtt_GetCodepointBitmapBox(&f,(int)cp,scale,scale,&x0,&y0,&x1,&y1);
      if(x1>x0){ mnx=std::min(mnx,pen+x0); mxx=std::max(mxx,pen+x1); mny=std::min(mny,(float)y0); mxy=std::max(mxy,(float)y1); }
      pen += a*scale; }
    Res r{0,0}; if(mxx>mnx){ r.w=mxx-mnx; r.h=mxy-mny; }
    return r;
  };
  const char *words[]={"something","unhappy","nobody","coming","YouTube","hello","love","a","情不自禁爱上了你","我"};
  printf("raster=%.0f  lineH=%.1f lineStep=%.1f\n", raster, lineH, lineStep);
  printf("%-16s  %8s %8s   old(>128)   new(>1024)\n","word(组)","gw","gh");
  for(const char *w:words){ Res r=measure(w);
    printf("%-16s  %8.1f %8.1f   %-10s   %s\n", w, r.w, r.h,
      (r.w>128||r.h>128)?"SKIP":"ok", (r.w>1024||r.h>1024)?"SKIP":"ok"); }
  // 带翻译：同一 charIdx 组横跨原文行 + 译文行
  Res o=measure("情不自禁"), t=measure("I cannot help falling in love");
  float gh = lineStep + o.h;
  printf("\n[带翻译合并组] 原文行高=%.1f 译文行高=%.1f 行距=%.1f -> 组高 gh=%.1f  old(>128)=%s  new(%s)\n",
      o.h, t.h, lineStep, gh, gh>128?"SKIP":"ok", gh>1024?"SKIP":"ok");
  return 0;
}
