#include "mobi.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
int main(int argc,char **argv) {
 if(argc!=3)return 2;
 MOBIData *m=mobi_init(); FILE *f=fopen(argv[1],"rb"); if(!m||!f)return 3;
 MOBI_RET r=mobi_load_file(m,f); fclose(f);
 if(r!=MOBI_SUCCESS||!mobi_is_replica(m)){fprintf(stderr,"Not accepted as Print Replica: %d\n",r);return 4;}
 MOBIRawml *raw=mobi_init_rawml(m); if(!raw)return 5;
 r=mobi_parse_rawml(raw,m); if(r!=MOBI_SUCCESS){fprintf(stderr,"RawML error: %d\n",r);return 6;}
 MOBIPart *part=raw->flow; while(part&&part->type!=T_PDF)part=part->next;
 if(!part){fprintf(stderr,"No PDF flow\n");return 7;}
 f=fopen(argv[2],"rb"); if(!f)return 8;
 fseek(f,0,SEEK_END);long n=ftell(f);rewind(f);unsigned char *data=malloc(n);if(!data)return 9;
 if(fread(data,1,n,f)!=(size_t)n||part->size!=(size_t)n||memcmp(data,part->data,n)){fprintf(stderr,"PDF bytes differ\n");return 10;}
 fclose(f);free(data);mobi_free_rawml(raw);mobi_free(m);
 printf("HOST_PRINT_REPLICA_EXACT_PDF_PASS bytes=%ld\n",n);return 0;
}
