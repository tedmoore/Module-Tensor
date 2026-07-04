MatMix : MT_Module {
	var <synth, cb;

	*initClass {
		StartUp.defer{
			SynthDef(\matmixmod,{
				arg inBus, outBus, cb, gate = 1, pauseGate = 1;
				var sig, muls, outsig;
				sig = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				muls = In.kr(cb,ModuleTensor.numChannelsPerBus * ModuleTensor.numChannelsPerBus).dbamp;

				outsig = ModuleTensor.numChannelsPerBus.collect{
					arg i;
					ModuleTensor.numChannelsPerBus.collect{
						arg j;
						var muloffset = (i*ModuleTensor.numChannelsPerBus) + j;
						sig[i] * muls[muloffset];
					}.sum;
				};

				/*				outsig[0] = (sig[0] * muls[0]) + (sig[1] * muls[1]) + (sig[2] * muls[2]) + (sig[3] * muls[3]);
				outsig[1] = (sig[0] * muls[4]) + (sig[1] * muls[5]) + (sig[2] * muls[6]) + (sig[3] * muls[7]);
				outsig[2] = (sig[0] * muls[8]) + (sig[1] * muls[9]) + (sig[2] * muls[10]) + (sig[3] * muls[11]);
				outsig[3] = (sig[0] * muls[12]) + (sig[1] * muls[13]) + (sig[2] * muls[14]) + (sig[3] * muls[15]);*/

				outsig = outsig * PauseFreeGate(gate,pauseGate);
				Out.ar(outBus,outsig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;
		var width = 50;
		var matview = VLayout();

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,ModuleTensor.numChannelsPerBus * ModuleTensor.numChannelsPerBus);

		synth = Synth(\matmixmod,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		matview.add(
			HLayout(*
				ModuleTensor.numChannelsPerBus.collect{
					arg i;
					StaticText(win,Rect(0,0,width+20,20)).string_("In %".format(i));
				}
			)
		);

		ModuleTensor.numChannelsPerBus.do{
			arg i;
			var hl = HLayout();

			ModuleTensor.numChannelsPerBus.do{
				arg j;
				var index = (i*4) + j;
				var val = -130;
				if(i == j,{val = 0});

				hl.add(
					NumberBox()
					.clipLo_(-130)
					.clipHi_(0)
					.action_({
						arg nb;
						cb.setAt(index,nb.value);
					})
					.valueAction_(val)
				);
			};

			hl.add(
				StaticText(win,Rect(0,0,width,20)).string_("Out %".format(i))
			);

			matview.add(hl);
		};

		this.addGui(matview);

		this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		win.close;
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
