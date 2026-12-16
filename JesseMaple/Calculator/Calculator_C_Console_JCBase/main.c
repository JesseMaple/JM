#include <stdio.h>
#include <math.h>
#include "lib/JCBase/JCBase/JC_String.h"
#include "lib/JCBase/JCBase/JC_IO.h"
#include "lib/JCBase/JCBase/JC_StringCommon.h"
#include "lib/JCBase/JCBase/JC_crazyString.h"
#include "parser.h"

#ifdef _WIN32
#include <windows.h>
#endif

#define CAL_C_JCBASE_VERSION "0.26.1.0"

static void
    method ( )
    {
        printf
            (
             "+       --加法\n"
             "-       --减法\n"
             "*       --乘法\n"
             "/       --小数除法\n"
             "//      --整数除法（向0取整）\n"
             "%%      --取模除法\n"
             "^       --幂（右结合）\n"
             "&       --开方（左被开方数，右次数，右结合）\n"
            );
    }

static void
    help ( )
    {
        printf
            (
             "help\n"
             "version\n"
             "start\n"
             "method\n"
             "return\n"
             "exit\n"
            );
    }

static void print_number ( CalcNumber value )
    {
        /* 清掉复数运算带来的微小误差，例如 (-2)&2 的实部 8e-17 */
        double scale = fabs ( value.re ) > fabs ( value.im ) ? fabs ( value.re ) : fabs ( value.im );
        if ( scale > 0.0 && fabs ( value.re ) < 1e-12 * scale )
            {
                value.re = 0.0;
            }
        if ( scale > 0.0 && fabs ( value.im ) < 1e-12 * scale )
            {
                value.im = 0.0;
            }

        if ( value.im == 0.0 )
            {
                printf ( "= %g\n" , value.re );
            }
        else if ( value.re == 0.0 )
            {
                printf ( "= %gi\n" , value.im );
            }
        else if ( value.im < 0.0 )
            {
                printf ( "= %g-%gi\n" , value.re , - value.im );
            }
        else
            {
                printf ( "= %g+%gi\n" , value.re , value.im );
            }
    }

int
    main ( )
    {
        #ifdef _WIN32
        SetConsoleOutputCP ( CP_UTF8 );   /* 让控制台按 UTF-8 显示中文 */
        #endif
        while ( true )
            {
                printf ( "Calculator > " );
                jc_String input = jcio_readLineString ( stdin );
                if ( jcstr_equalsIgnoreCaseWithCh ( input , "exit" , JC_SPACE_ASCII ) )
                    {
                        jcstr_delete ( input );
                        break;
                    }

                if ( jcstr_equalsIgnoreCaseWithCh ( input , "help" , JC_SPACE_ASCII ) )
                    {
                        help ( );
                    }
                else if ( jcstr_equalsIgnoreCaseWithCh ( input , "version" , JC_SPACE_ASCII ) )
                    {
                        printf ( "Calculator_C_JCBase version %s\n" , CAL_C_JCBASE_VERSION );
                    }
                else if ( jcstr_equalsIgnoreCaseWithCh ( input , "start" , JC_SPACE_ASCII ) )
                    {
                        jc_czyString exit_cmd = jccstr_newFrom ( "return" , 7 );
                        while ( true )
                            {
                                printf ( "Expression > " );
                                jc_czyString expression = jccstr_read ( stdin , true );
                                if ( expression == nullptr )
                                    {          /* 输入结束 */
                                        printf ( "\n" );
                                        jccstr_delete ( expression );
                                        break;
                                    }
                                if ( jccstr_equals ( expression , exit_cmd ) )
                                    {
                                        jccstr_delete ( expression );
                                        break;
                                    }
                                if ( jccstr_isBlank ( expression ) )
                                    {     /* 空行退出 */
                                        jccstr_delete ( expression );
                                        break;
                                    }

                                ParseResult result = parse_expression ( expression );
                                for ( size_t i = 0 ; i < result.count ; ++ i )
                                    {
                                        if ( result.entries[i].isError )
                                            {
                                                printf ( "Error: %s\n" , result.entries[i].error );
                                            }
                                        else
                                            {
                                                print_number ( result.entries[i].value );
                                            }
                                    }
                                parse_result_free ( & result );

                                jccstr_delete ( expression );
                            }
                        jccstr_delete ( exit_cmd );
                    }
                else if ( jcstr_equalsIgnoreCaseWithCh ( input , "method" , JC_SPACE_ASCII ) )
                    {
                        method ( );
                    }
                else
                    {
                        printf ( "Invalid command\n" );
                    }
                jcstr_delete ( input );
            }
        return 0;
    }
