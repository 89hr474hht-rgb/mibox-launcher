// LaunchOS's animated wallpapers and sleep scenes: a shared head, one scene() per '#' block, and the tail that adds
// the extra motion, the brightness and a little noise against banding. SceneView joins head + scene + tail.
precision highp float;
uniform vec2 r;
uniform float t;
uniform float light;
uniform float fx;
uniform mediump sampler2D tx;
uniform vec3 a;
uniform vec3 b;
uniform vec3 c;
uniform vec3 d;
float h1(vec2 p){p=fract(p*vec2(123.34,456.21));p+=dot(p,p+45.32);return fract(p.x*p.y);}
// Smooth noise read from a picture of 256 random points a side, made once by SceneView.
float n2(vec2 p){vec2 i=floor(p),f=p-i;return texture2D(tx,(i+f*f*(3.-2.*f)+.5)/256.).r;}
float fb(vec2 p){float v=0.,w=.5;for(int i=0;i<4;i++){v+=w*n2(p);p=p*2.03+vec2(17.3,9.1);w*=.5;}return v;}
float st(vec2 p,float s,float k){vec2 q=p*s,i=floor(q),f=fract(q)-.5;float h=h1(i);vec2 o=(vec2(h1(i+3.1),h1(i+7.7))-.5)*.7;float m=smoothstep(.09,.0,length(f-o))*step(k,h);return m*(.55+.45*sin(t*(.6+h*1.7)+h*40.));}
float ridge(float x,float s,float o){return n2(vec2(x*s+o,o))*.65+n2(vec2(x*s*2.7+o,o+4.))*.25+n2(vec2(x*s*7.+o,o+9.))*.1;}
#AURORE
vec3 scene(vec2 u,vec2 p){
vec3 k=mix(a*1.5,a*.35,u.y);
float s=st(p,38.,.93)*u.y;
vec3 o=k+s*.8;
for(int i=0;i<3;i++){float j=float(i);
float x=p.x*1.1+j*.7;
float w=n2(vec2(x*1.4+t*.05,t*.04+j*3.))*.34+n2(vec2(x*3.7-t*.07,j*7.))*.09;
float y=u.y-(.40+j*.09)-w*.75;
float ray=.55+.45*n2(vec2(x*16.+w*14.,t*.25+j));
float e=smoothstep(-.03,.02,y)*exp(-max(y,0.)*(4.4+j*1.2));
o+=mix(b,c,clamp(y*3.4,0.,1.))*e*ray*(.62-j*.13);}
float g=ridge(p.x,1.1,2.)*.22+.03;
o=mix(o,a*.22,smoothstep(.004,-.004,u.y-g-.02));
float g2=ridge(p.x,2.3,8.)*.15;
return mix(o,a*.08,smoothstep(.004,-.004,u.y-g2));}
#SOIE
vec3 scene(vec2 u,vec2 p){
vec2 q=p*mat2(.86,-.5,.5,.86);
float w=q.y*2.3+.55*sin(q.x*1.5+t*.11)+.34*sin(q.x*2.9-t*.08+q.y*1.6);
float f=0.,z=0.;
for(int i=0;i<5;i++){float j=float(i);
float v=sin(w*(1.25+j*.34)+j*1.9+t*(.07+j*.013)+.7*sin(q.x*(.8+j*.23)+j));
float e=pow(1.-abs(v),5.);f+=e*(.5-j*.06);z+=v*.2;}
vec3 o=a*.55+mix(a,b,smoothstep(-.7,.8,z))*.42;
o+=mix(b,c,smoothstep(.0,1.1,f))*f*.42;
o+=d*pow(f,4.)*.12;
return o*(.45+.75*smoothstep(1.35,.1,length(u-vec2(.68,.55))));}
#PRISME
vec3 scene(vec2 u,vec2 p){
vec2 m=vec2(1.24+.03*sin(t*.09),.56+.02*sin(t*.12));
vec2 q=p-m;float R=.21,l=length(q);
vec2 n=vec2(-.57,.82);
float s=dot(q,n),al=dot(q,vec2(.82,.57));
vec3 o=a*(.3+.5*exp(-l*2.2));
float g=.75+.25*n2(vec2(al*3.-t*.12,s*9.));
float beam=exp(-abs(s)*70.)*smoothstep(.0,-.25,al+R*.6);
o+=d*beam*.75*g+d*exp(-abs(s)*13.)*smoothstep(.0,-.4,al+R*.6)*.09;
float out1=smoothstep(R*.55,R*1.05,al);
for(int i=0;i<7;i++){float j=float(i)/6.;
float an=(j-.5)*.36+.012*sin(t*.2+j*5.);
float dd=s-al*an;
vec3 col=mix(c,b,j);
o+=mix(col,d,.25*exp(-abs(j-.5)*8.))*exp(-abs(dd)*(30./(.25+max(al,0.))))*out1*.34*g*exp(-max(al,0.)*.5);}
float ed=smoothstep(.007,.0,abs(l-R));
o=mix(o,o*.55+a*.5+d*.05,smoothstep(R,R-.004,l)*.8);
o+=smoothstep(R,R-.05,l)*mix(c,b,smoothstep(-.1,.1,s))*exp(-abs(s)*22.)*.5;
o+=ed*mix(c,b,smoothstep(-.17,.17,s))*(.35+.65*abs(s)/R);
o+=pow(max(0.,1.-abs(l-R)*30.),2.)*.05*d;
return o;}
#MAREE
vec3 scene(vec2 u,vec2 p){
float H=.44;vec2 m=vec2(1.28,.71);
vec3 o;
if(u.y>H){float y=(u.y-H)/(1.-H);
o=mix(b*.62,a*.8,pow(y,.55));
float cl=fb(vec2(p.x*1.4+t*.012,y*4.2));
o=mix(o,b*.32+a*.4,smoothstep(.45,.85,cl)*.65*(1.-y*.6));
float l=length(p-m);
o+=d*(smoothstep(.058,.054,l)*.88+exp(-l*8.)*.2+exp(-l*2.7)*.1);
o+=st(p,34.,.95)*y*.55;
}else{float y=(H-u.y)/H;float z=1./(y+.035);
float w=n2(vec2(p.x*(4.+z*1.1)+t*.1,z*4.4+t*.35))+.5*n2(vec2(p.x*(5.+z*2.3)-t*.14,z*5.+t*.5));
o=mix(b*.42,a*.45,pow(y,.45));
o+=b*(w-.75)*.13*(1.-y*.4);
float sp=exp(-pow((p.x-m.x)/(.05+y*.24),2.));
o+=d*sp*smoothstep(.72,1.18,w)*(.75-.35*y);
o+=c*exp(-y*26.)*.12;}
return o;}
#NEBULEUSE
vec3 scene(vec2 u,vec2 p){
vec2 q=p*1.35+vec2(t*.006,t*.004);
float w=fb(q+vec2(0.,t*.012));
float v=fb(q*1.3+w*1.9+vec2(3.1,-t*.01));
float k=fb(q*2.4-w*1.2+7.);
vec3 o=a*.35;
o+=mix(b,c,smoothstep(.35,.75,k))*pow(smoothstep(.24,.78,v),1.35)*1.05;
o+=d*pow(smoothstep(.42,.85,v*k*1.9),2.)*.5;
o*=.45+.55*smoothstep(.2,.6,fb(q*1.9+11.));
o+=st(p,26.,.94)*.8+st(p+4.,58.,.9)*.36;
return o;}
#BRAISES
vec3 scene(vec2 u,vec2 p){
float hz=fb(vec2(p.x*1.8,u.y*2.2-t*.09));
vec3 o=a*.35+b*pow(1.-u.y,2.6)*(.35+.75*hz)*.75;
o+=c*pow(1.-u.y,7.)*(.3+hz*.6)*.75;
for(int i=0;i<4;i++){float j=float(i),s=7.+j*4.;
vec2 q=p*s;q.y-=t*(.55+j*.22);q.x+=sin(q.y*.6+t*.3+j*2.)*.42;
vec2 g=floor(q),f=fract(q)-.5;float h=h1(g+j*13.);
vec2 k=(vec2(h1(g+1.7),h1(g+5.3))-.5)*.6;
float l=length((f-k)*vec2(1.,.8));
float on=step(.72,h)*smoothstep(1.02,.15,u.y+h*.25);
float fl=.6+.4*sin(t*(2.+h*4.)+h*50.);
o+=(mix(c,d,.35)*smoothstep(.075,.0,l)+c*exp(-l*13.)*.35)*on*fl*(1.05-j*.18);}
return o;}
#DUNES
vec3 scene(vec2 u,vec2 p){
vec2 m=vec2(1.2,.55+.012*sin(t*.05));
vec3 o=mix(c*.62,mix(b*.5,a*.7,smoothstep(.45,1.,u.y)),smoothstep(.3,.82,u.y));
float l=length(p-m);
o+=d*smoothstep(.102,.098,l)*.6+c*exp(-l*3.8)*.36;
o+=c*(fb(vec2(p.x*.9+t*.012,u.y*7.))-.5)*.13*smoothstep(.35,.6,u.y);
for(int i=0;i<5;i++){float j=float(i);
float x=p.x+t*(.0016+.0022*j)+j*3.7;
float y=.46-j*.085+(ridge(x,.7+j*.22,j*5.)-.5)*(.2-j*.012);
vec3 q=mix(mix(c*.42,b*.36,j*.3),a*.16,j/4.2);
float e=smoothstep(.003,-.003,u.y-y);
q+=c*.16*exp(-max(y-u.y,0.)*22.)*(1.-j*.19);
o=mix(o,q,e);}
return o;}
#VILLE
vec3 scene(vec2 u,vec2 p){
vec3 o=mix(b*.42,a*.5,smoothstep(.05,.95,u.y))+c*exp(-abs(u.y-.2)*6.)*.13;
for(int i=0;i<3;i++){float j=float(i),s=3.1-j*.72;
vec2 q=p*s+vec2(t*(.018+j*.012)+j*5.,sin(t*.05+j)*.1+j*2.3);
vec2 g=floor(q),f=fract(q)-.5;float h=h1(g+j*9.);
vec2 k=(vec2(h1(g+2.3),h1(g+6.1))-.5)*.36;float R=.13+.12*h1(g+8.8),l=length(f-k);
float disc=smoothstep(R,R-.028-j*.012,l)*(.55+.5*smoothstep(R*.45,R,l));
vec3 q2=h>.66?c:h>.34?b*1.25:d*.75;
o+=q2*disc*step(.38,h)*(.16+.1*sin(t*.3+h*30.))*smoothstep(1.02,.35,u.y);}
for(int i=0;i<2;i++){float j=float(i),w=11.+j*6.;
float x=p.x+j*.37+t*.0015*(j+1.),k=floor(x*w),hh=(.13+.24*h1(vec2(k,j)))*(1.-j*.32);
float e=step(u.y,hh);vec3 q=a*(.34-.2*j);
vec2 wq=vec2(fract(x*w)*4.,u.y*64.);vec2 wi=floor(wq);
float on=step(.74,h1(wi+k*3.1+j*50.))*step(.2,fract(wq.x))*step(.35,fract(wq.y))*step(.5,wi.x)*step(u.y,hh-.012);
on*=.45+.55*step(.12,fract(h1(wi+k)*7.+t*.01));
q+=mix(c,d,.35)*on*.5;
o=mix(o,q,e);}
return o;}
#ENCRE
vec3 scene(vec2 u,vec2 p){
vec2 q=p*1.15;
vec2 w=vec2(fb(q+t*.024),fb(q+vec2(5.2,1.3)-t*.019));
vec2 v=vec2(fb(q+2.6*w+vec2(1.7,9.2)+t*.016),fb(q+2.6*w+vec2(8.3,2.8)-t*.013));
float f=fb(q+2.9*v);
vec3 o=mix(a*.35,b*.85,smoothstep(.22,.72,f));
o=mix(o,c,smoothstep(.42,.86,v.x)*.62);
o+=d*pow(smoothstep(.5,.98,f*v.y*2.1),2.)*.4;
return o*(.34+.86*smoothstep(.2,.68,f));}
#LIGNES
vec3 scene(vec2 u,vec2 p){
vec3 o=vec3(0.);
for(int i=0;i<16;i++){float j=float(i)/15.;
float x=p.x*(1.1+j*.3);
float y=.12+j*.56+(n2(vec2(x*1.5+t*.045,j*2.4+t*.03))-.5)*(.36-.16*j)+.011*sin(x*5.3-t*.09+j*19.);
float e=abs(u.y-y);
if(e<.0042)o+=mix(c,b,j)*smoothstep(.0042,.0008,e)*(.62-.3*j)*(.35+.65*n2(vec2(x*1.2-t*.06,j*3.)));}
return o+a*.05;}
#BULLES
vec3 scene(vec2 u,vec2 p){
vec3 o=a*.1;
for(int i=0;i<6;i++){float j=float(i);
vec2 m=vec2(.89+.62*sin(t*(.05+j*.007)+j*2.1),.5+.3*cos(t*(.043+j*.009)+j*1.3));
float R=.13+.05*sin(j*4.+t*.07);vec2 q=p-m;float l=length(q);
float e=exp(-abs(l-R)*46.)+.35*exp(-abs(l-R)*11.);
float an=.5+.5*sin(atan(q.y,q.x)+j+t*.1);
o+=mix(b,c,an)*e*.42;
o+=d*pow(max(0.,1.-abs(l-R)*110.),2.)*pow(an,6.)*.5;
o+=mix(b,c,an)*smoothstep(R,0.,l)*.035;}
return o;}
#ORBITE
vec3 scene(vec2 u,vec2 p){
vec3 o=a*.22+st(p,30.,.94)*.6+st(p+9.,60.,.92)*.26;
o+=b*pow(fb(p*1.2+vec2(t*.004,3.)),3.)*.42;
vec2 m=vec2(1.2,.52);vec2 q=p-m;float R=.27,l=length(q);
vec2 e=vec2(q.x*.956+q.y*.292,(q.y*.956-q.x*.292)*4.6);
float rl=length(e);
float ring=smoothstep(.36,.38,rl)*smoothstep(.62,.6,rl)*(.35+.65*n2(vec2(rl*62.,1.)))*(.4+.6*smoothstep(.33,.5,rl));
ring*=.75+.25*n2(vec2(atan(e.y,e.x)*9.+t*.05,rl*22.));
float back=step(0.,e.y);
vec3 rc=mix(c,d,.35)*ring*.5;
o+=rc*back;
if(l<R){vec3 N=vec3(q/R,sqrt(max(0.,1.-l*l/(R*R))));
float li=max(0.,dot(N,normalize(vec3(-.62,.48,.42))));
float bd=fb(vec2(e.x*1.3+t*.012,e.y*1.9))*.6+n2(vec2(q.x*2.+t*.02,e.y*5.))*.4;
vec3 s=mix(b,c,smoothstep(.3,.72,bd));
o=s*(.02+pow(li,.85)*.95)+d*pow(li,9.)*.12;
o+=c*pow(1.-N.z,3.)*li*.7;
o*=smoothstep(R,R-.004,l);}
o+=c*exp(-max(l-R,0.)*16.)*step(R,l)*.12*smoothstep(.2,-.3,q.x-q.y);
return mix(o,o*.35+rc,(1.-back)*step(.003,ring)*clamp(ring*2.2,0.,1.));}
#NOIR
vec3 scene(vec2 u,vec2 p){return vec3(0.);}
#PINEDE
float pin(vec2 p,float s,float o,float H){float x=p.x*s+o,k=floor(x),f=fract(x)-.5;float v=0.;
for(int i=-1;i<2;i++){float j=float(i),h=h1(vec2(k+j,o));float g=f-j-(h-.5)*.7;
float top=H*(.6+.6*h);float y=(top-p.y)*s;
float w=y*(.2+.05*h)*(.66+.42*fract(y*4.6+h));
v=max(v,step(abs(g),max(w,.012))*step(0.,y));}return v;}
vec3 scene(vec2 u,vec2 p){
vec3 o=mix(b*.62,a*.75,smoothstep(.2,1.,u.y));
vec2 m=vec2(.62,.74);float l=length(p-m);
o+=d*(smoothstep(.052,.049,l)*.72+exp(-l*6.)*.2)+c*exp(-l*2.2)*.1;
o+=st(p,36.,.95)*u.y*.5;
o=mix(o,b*.38+a*.2,smoothstep(.003,-.003,u.y-.3-ridge(p.x,.9,3.)*.26));
for(int i=0;i<3;i++){float j=float(i);
float fog=fb(vec2(p.x*1.3+t*(.02+.012*j)+j*5.,u.y*3.4+j));
o=mix(o,b*.55+c*.1,smoothstep(.42,.85,fog)*exp(-pow((u.y-(.3-j*.09))*7.,2.))*.62);
float e=max(pin(p,7.-j*1.7,j*17.,.4-j*.05),pin(p,8.6-j*2.,j*17.+5.,.33-j*.05));
o=mix(o,mix(b*.2+a*.16,a*.07,j*.5),e);}
return o;}
#
vec3 over(vec3 o,vec2 u,vec2 p){
if(fx<.5)return o;
if(fx<1.5){for(int i=0;i<3;i++){float j=float(i),s=5.+j*4.;vec2 q=p*s+vec2(t*.05*(j+1.),-t*.035*(j+1.)+sin(t*.1+j));vec2 g=floor(q);float h=h1(g+j*7.);vec2 k=(vec2(h1(g+1.),h1(g+2.))-.5)*.7;o+=d*smoothstep(.05,.0,length(fract(q)-.5-k))*step(.6,h)*(.16+.14*sin(t*.7+h*40.));}return o;}
if(fx<2.5){for(int i=0;i<4;i++){float j=float(i),s=5.+j*3.6;vec2 q=p*s;q.y+=t*(.5-j*.03);q.x+=sin(t*.35+q.y*.7+j*2.)*.35;vec2 g=floor(q);float h=h1(g+j*7.);vec2 k=(vec2(h1(g+1.),h1(g+2.))-.5)*.6;o+=vec3(.9,.95,1.)*smoothstep(.075,.02,length(fract(q)-.5-k))*step(.55,h)*(.5-j*.09);}return o;}
if(fx<3.5){for(int i=0;i<9;i++){float j=float(i);vec2 m=vec2(.89+.8*sin(t*(.06+.011*j)+j*2.4),.34+.26*sin(t*(.09+.007*j)+j*4.1));float l=length(p-m);float k=pow(.5+.5*sin(t*(.8+.13*j)+j*3.),2.);o+=vec3(1.,.86,.42)*(smoothstep(.0055,.001,l)+exp(-l*42.)*.42)*k;}return o;}
if(fx<4.5){for(int i=0;i<3;i++){float j=float(i);vec2 q=vec2(p.x*(26.+j*15.)+p.y*3.,p.y*(1.7+j*.5)+t*(2.3-j*.4));vec2 g=floor(q);float h=h1(g+j*5.);vec2 f=fract(q);o+=vec3(.75,.85,1.)*step(.74,h)*smoothstep(.1,.0,abs(f.x-.5))*smoothstep(.0,.5,f.y)*smoothstep(.62,.5,f.y)*(.22-j*.05);}return o;}
for(int i=0;i<2;i++){float j=float(i),T=t/(7.+j*4.)+j*.43,k=floor(T),f=fract(T)*6.;if(f<1.){vec2 s=vec2(.25+1.3*h1(vec2(k,j)),.72+.24*h1(vec2(j,k)));vec2 v=normalize(vec2(-.86,-.36-.2*h1(vec2(k,9.))));vec2 q=p-s-v*f*.95;float al=dot(q,-v),pe=abs(dot(q,vec2(-v.y,v.x)));o+=d*exp(-pe*520.)*smoothstep(.34,.0,al)*step(0.,al)*sin(f*3.14)*.95;}}
return o;}
void main(){
vec2 u=gl_FragCoord.xy/r;vec2 p=vec2(u.x*r.x/r.y,u.y);
vec3 o=over(max(scene(u,p),0.),u,p);
o*=light;o=o/(1.+o*.18);
o+=(h1(gl_FragCoord.xy+fract(t))-.5)/170.;
gl_FragColor=vec4(o,1.);}
