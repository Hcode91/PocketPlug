// the database of cartridges: the XML file, built in by nestopia_api.cpp
extern "C" const unsigned char nst_db_xml_start[], nst_db_xml_end[];
#define nst_db_xml nst_db_xml_start
#define nst_db_xml_len (unsigned(nst_db_xml_end - nst_db_xml_start))
