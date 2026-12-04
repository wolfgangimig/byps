//
// Serializer for byps.test.api.remote.BRequest_RemoteProcessingEx_getClientIp
// 
// THIS FILE HAS BEEN GENERATED. DO NOT MODIFY.
//

using System;
using System.Collections.Generic;
using byps;

namespace byps.test.api.remote
{
	
	public class BSerializer_2011915397 : BSerializer {
		
		public readonly static BSerializer instance = new BSerializer_2011915397();
		
		public BSerializer_2011915397()
			: base(2011915397) {}
		
		public BSerializer_2011915397(int typeId)
			: base(typeId) {}
		
		
		public override Object read(Object obj1, BInput bin1, long version)
		{
			BInputBin bin = (BInputBin)bin1;
			BRequest_RemoteProcessingEx_getClientIp obj = (BRequest_RemoteProcessingEx_getClientIp)(obj1 != null ? obj1 : bin.onObjectCreated(new BRequest_RemoteProcessingEx_getClientIp()));
			
			BBufferBin bbuf = bin.bbuf;
			
			return obj;
		}
		
	}
} // namespace
